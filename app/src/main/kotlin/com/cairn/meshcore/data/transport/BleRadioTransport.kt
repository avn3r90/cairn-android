package com.cairn.meshcore.data.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.RadioTransport
import com.cairn.meshcore.protocol.TransportState
import com.cairn.meshcore.protocol.TransportType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class BleScanDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val hasMeshCoreService: Boolean
)

class BleScanner(private val context: Context) {
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter

    private val _devices = MutableStateFlow<List<BleScanDevice>>(emptyList())
    val devices: StateFlow<List<BleScanDevice>> = _devices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var callback: ScanCallback? = null

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        if (_isScanning.value) return
        _devices.value = emptyList()
        _isScanning.value = true

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = result.scanRecord?.deviceName ?: dev.name ?: "Unknown (${dev.address.takeLast(5)})"
                val serviceUuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().uppercase() }.orEmpty()
                val hasNus = serviceUuids.contains(MeshCoreConstants.BLE_SERVICE_UUID.uppercase())
                if (!hasNus && !name.contains("MeshCore", ignoreCase = true) && !name.contains("Cairn", ignoreCase = true)) {
                    return
                }
                val item = BleScanDevice(
                    address = dev.address,
                    name = name,
                    rssi = result.rssi,
                    hasMeshCoreService = hasNus
                )
                val current = _devices.value.toMutableList()
                val idx = current.indexOfFirst { it.address == item.address }
                if (idx >= 0) current[idx] = item else current.add(item)
                current.sortByDescending { it.rssi }
                _devices.value = current
            }

            override fun onScanFailed(errorCode: Int) {
                _isScanning.value = false
            }
        }
        callback = cb

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(emptyList<ScanFilter>(), settings, cb)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = callback ?: return
        callback = null
        _isScanning.value = false
        runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
    }
}

/**
 * BLE Nordic UART Service (NUS) transport for MeshCore Companion Protocol.
 * Service: 6E400001-B5A3-F393-E0A9-E50E24DCCA9E
 * RX (App -> Radio): 6E400002-...
 * TX (Radio -> App): 6E400003-...
 */
class BleRadioTransport(
    private val context: Context,
    private val deviceAddress: String,
    private val deviceName: String
) : RadioTransport {

    override val transportType: TransportType = TransportType.BLE

    private val _connectionState = MutableStateFlow<TransportState>(TransportState.Disconnected)
    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 1024)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()

    private val writeMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var rxChar: BluetoothGattCharacteristic? = null
    private var txChar: BluetoothGattCharacteristic? = null

    private var readySignal: CompletableDeferred<Unit>? = null
    private var writeAckChannel: Channel<Int>? = null

    @Volatile
    var negotiatedMtu: Int? = null
        private set

    override suspend fun connect() = connect(autoConnect = false)

    @SuppressLint("MissingPermission")
    suspend fun connect(autoConnect: Boolean) {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = TransportState.Error("Bluetooth is disabled")
            throw IllegalStateException("Bluetooth is disabled")
        }

        val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
        _connectionState.value = TransportState.Connecting(deviceName)
        val signal = CompletableDeferred<Unit>()
        readySignal = signal
        writeAckChannel = Channel(Channel.CONFLATED)

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS && newState != BluetoothProfile.STATE_CONNECTED) {
                    _connectionState.value = TransportState.Error("BLE error $status")
                    signal.completeExceptionally(IllegalStateException("BLE error $status"))
                    g.close()
                    return
                }
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        g.requestMtu(512)
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        _connectionState.value = TransportState.Disconnected
                        if (!signal.isCompleted) {
                            signal.completeExceptionally(IllegalStateException("Disconnected during setup"))
                        }
                        g.close()
                    }
                }
            }

            override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
                negotiatedMtu = if (status == BluetoothGatt.GATT_SUCCESS) mtu else 23
                g.discoverServices()
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    signal.completeExceptionally(IllegalStateException("Service discovery failed: $status"))
                    return
                }
                val service = g.getService(UUID.fromString(MeshCoreConstants.BLE_SERVICE_UUID))
                if (service == null) {
                    signal.completeExceptionally(IllegalStateException("Nordic UART Service not found"))
                    return
                }
                val rx = service.getCharacteristic(UUID.fromString(MeshCoreConstants.BLE_RX_CHAR_UUID))
                val tx = service.getCharacteristic(UUID.fromString(MeshCoreConstants.BLE_TX_CHAR_UUID))
                if (rx == null || tx == null) {
                    signal.completeExceptionally(IllegalStateException("NUS RX/TX characteristics missing"))
                    return
                }
                rxChar = rx
                txChar = tx

                g.setCharacteristicNotification(tx, true)
                val cccd = tx.getDescriptor(UUID.fromString(MeshCoreConstants.BLE_CCCD_UUID))
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    }
                } else {
                    _connectionState.value = TransportState.Connected(deviceName)
                    signal.complete(Unit)
                }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    _connectionState.value = TransportState.Connected(deviceName)
                    signal.complete(Unit)
                } else {
                    signal.completeExceptionally(IllegalStateException("CCCD write failed: $status"))
                }
            }

            override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                writeAckChannel?.trySend(status)
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (characteristic.uuid.toString().equals(MeshCoreConstants.BLE_TX_CHAR_UUID, ignoreCase = true)) {
                    @Suppress("DEPRECATION")
                    val bytes = characteristic.value ?: return
                    _incomingFrames.tryEmit(bytes.copyOf())
                }
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid.toString().equals(MeshCoreConstants.BLE_TX_CHAR_UUID, ignoreCase = true)) {
                    _incomingFrames.tryEmit(value.copyOf())
                }
            }
        }

        gatt = device.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
        val timeoutMs = if (autoConnect) 60_000L else 15_000L
        try {
            withTimeout(timeoutMs) { signal.await() }
        } catch (e: Throwable) {
            // Always release stale GATT handle on timeout/failure so Android doesn't exhaust GATT slots
            disconnect()
            throw e
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun disconnect() {
        val g = gatt
        gatt = null
        rxChar = null
        txChar = null
        writeAckChannel?.close()
        writeAckChannel = null
        negotiatedMtu = null
        runCatching {
            g?.disconnect()
            g?.close()
        }
        _connectionState.value = TransportState.Disconnected
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendFrame(frame: ByteArray) {
        writeMutex.withLock {
            val g = gatt ?: throw IllegalStateException("BLE not connected")
            val rx = rxChar ?: throw IllegalStateException("BLE RX characteristic missing")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val res = g.writeCharacteristic(rx, frame, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                if (res != android.bluetooth.BluetoothStatusCodes.SUCCESS) {
                    throw IllegalStateException("BLE writeCharacteristic failed: $res")
                }
            } else {
                @Suppress("DEPRECATION")
                rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                @Suppress("DEPRECATION")
                rx.value = frame
                @Suppress("DEPRECATION")
                if (!g.writeCharacteristic(rx)) {
                    throw IllegalStateException("BLE writeCharacteristic returned false")
                }
            }
            withTimeout(5_000) {
                val status = writeAckChannel?.receive()
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    throw IllegalStateException("BLE write status=$status")
                }
            }
        }
    }
}
