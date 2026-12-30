package com.cairn.meshcore.data.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.RadioTransport
import com.cairn.meshcore.protocol.SerialFrameCodec
import com.cairn.meshcore.protocol.SerialFrameDecoder
import com.cairn.meshcore.protocol.TransportState
import com.cairn.meshcore.protocol.TransportType
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

data class UsbSerialDeviceInfo(
    val deviceId: Int,
    val title: String,
    val vendorId: Int,
    val productId: Int
)

object UsbSerialScanner {
    fun listDevices(context: Context): List<UsbSerialDeviceInfo> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
        return drivers.map { d ->
            val dev = d.device
            val title = dev.productName ?: "USB Serial (${String.format("%04X:%04X", dev.vendorId, dev.productId)})"
            UsbSerialDeviceInfo(
                deviceId = dev.deviceId,
                title = title,
                vendorId = dev.vendorId,
                productId = dev.productId
            )
        }
    }
}

/**
 * USB Serial transport using `usb-serial-for-android` (MIT) and MeshCore `<` / `>` framing.
 */
class UsbSerialRadioTransport(
    private val context: Context,
    private val deviceId: Int,
    private val baudRate: Int = MeshCoreConstants.DEFAULT_BAUD_RATE
) : RadioTransport {

    override val transportType: TransportType = TransportType.USB_SERIAL

    private val _connectionState = MutableStateFlow<TransportState>(TransportState.Disconnected)
    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 1024)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()

    private val writeMutex = Mutex()
    private val decoder = SerialFrameDecoder()
    private var port: UsbSerialPort? = null
    private var ioManager: SerialInputOutputManager? = null

    override suspend fun connect() {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: throw IllegalStateException("USB Manager unavailable")
        val drivers: List<UsbSerialDriver> = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
        val driver = drivers.firstOrNull { it.device.deviceId == deviceId }
            ?: throw IllegalStateException("USB device not found")

        val device = driver.device
        val label = device.productName ?: "USB ${device.deviceId}"
        _connectionState.value = TransportState.Connecting(label)

        if (!usbManager.hasPermission(device)) {
            val granted = requestUsbPermission(usbManager, device)
            if (!granted) {
                _connectionState.value = TransportState.Error("USB permission denied")
                throw SecurityException("USB permission denied")
            }
        }

        val connection = usbManager.openDevice(device)
            ?: throw IllegalStateException("Unable to open USB device")
        val serialPort = driver.ports.firstOrNull()
            ?: throw IllegalStateException("No serial port on USB device")

        withContext(Dispatchers.IO) {
            serialPort.open(connection)
            serialPort.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            serialPort.dtr = true
            serialPort.rts = true
        }

        decoder.reset()
        port = serialPort

        val manager = SerialInputOutputManager(serialPort, object : SerialInputOutputManager.Listener {
            override fun onNewData(data: ByteArray) {
                val packets = decoder.ingest(data)
                for (pkt in packets) {
                    if (pkt.isRxFrame) {
                        _incomingFrames.tryEmit(pkt.payload)
                    }
                }
            }

            override fun onRunError(e: Exception) {
                _connectionState.value = TransportState.Error(e.message ?: "USB serial error", e)
            }
        })
        ioManager = manager
        manager.start()
        _connectionState.value = TransportState.Connected(label)
    }

    private suspend fun requestUsbPermission(usbManager: UsbManager, device: UsbDevice): Boolean {
        val action = "${context.packageName}.USB_PERMISSION"
        val deferred = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == action) {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    deferred.complete(granted)
                }
            }
        }
        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        return try {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pi = PendingIntent.getBroadcast(context, 0, Intent(action), flags)
            usbManager.requestPermission(device, pi)
            withTimeout(20_000) { deferred.await() }
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    override suspend fun disconnect() {
        runCatching { ioManager?.stop() }
        ioManager = null
        withContext(Dispatchers.IO) {
            runCatching { port?.close() }
        }
        port = null
        decoder.reset()
        _connectionState.value = TransportState.Disconnected
    }

    override suspend fun sendFrame(frame: ByteArray) {
        val wrapped = SerialFrameCodec.wrapTxFrame(frame)
        writeMutex.withLock {
            val p = port ?: throw IllegalStateException("USB serial not connected")
            withContext(Dispatchers.IO) {
                p.write(wrapped, 2000)
            }
        }
    }
}
