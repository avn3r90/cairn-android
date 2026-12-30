/*
 * TCP framing adapted from meshcore-open (https://github.com/zjs81/meshcore-open)
 * Copyright (c) meshcore-open contributors
 * Licensed under the MIT License.
 */
package com.cairn.meshcore.data.transport

import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.RadioTransport
import com.cairn.meshcore.protocol.SerialFrameCodec
import com.cairn.meshcore.protocol.SerialFrameDecoder
import com.cairn.meshcore.protocol.TransportState
import com.cairn.meshcore.protocol.TransportType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

class TcpRadioTransport(
    private val host: String,
    private val port: Int = MeshCoreConstants.DEFAULT_TCP_PORT
) : RadioTransport {

    override val transportType: TransportType = TransportType.TCP_WIFI

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _connectionState = MutableStateFlow<TransportState>(TransportState.Disconnected)
    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 1024)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()

    private val writeMutex = Mutex()
    private val decoder = SerialFrameDecoder()
    private var socket: Socket? = null
    private var output: OutputStream? = null
    private var readJob: Job? = null

    override suspend fun connect() {
        val trimmedHost = host.trim()
        require(trimmedHost.isNotEmpty()) { "Host cannot be empty" }
        require(port in 1..65535) { "Invalid TCP port: $port" }
        val endpoint = "$trimmedHost:$port"
        _connectionState.value = TransportState.Connecting(endpoint)
        decoder.reset()

        val sock = Socket()
        try {
            withContext(Dispatchers.IO) {
                sock.connect(InetSocketAddress(trimmedHost, port), 10_000)
                sock.tcpNoDelay = true
                sock.keepAlive = true
            }
            socket = sock
            output = sock.getOutputStream()
            val input = sock.getInputStream()
            _connectionState.value = TransportState.Connected(endpoint)
            startReader(input)
        } catch (t: Throwable) {
            runCatching { sock.close() }
            _connectionState.value = TransportState.Error(t.message ?: "TCP connection failed", t)
            throw t
        }
    }

    private fun startReader(input: InputStream) {
        readJob?.cancel()
        readJob = scope.launch {
            val buf = ByteArray(1024)
            try {
                while (isActive) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (n > 0) {
                        val packets = decoder.ingest(buf.copyOfRange(0, n))
                        for (pkt in packets) {
                            if (pkt.isRxFrame) {
                                _incomingFrames.emit(pkt.payload)
                            }
                        }
                    }
                }
                if (_connectionState.value is TransportState.Connected) {
                    _connectionState.value = TransportState.Disconnected
                }
            } catch (t: Throwable) {
                if (isActive && _connectionState.value !is TransportState.Disconnected) {
                    _connectionState.value = TransportState.Error(t.message ?: "TCP read error", t)
                }
            }
        }
    }

    override suspend fun disconnect() {
        readJob?.cancel()
        readJob = null
        withContext(Dispatchers.IO) {
            runCatching { output?.close() }
            runCatching { socket?.close() }
        }
        output = null
        socket = null
        decoder.reset()
        _connectionState.value = TransportState.Disconnected
    }

    override suspend fun sendFrame(frame: ByteArray) {
        val wrapped = SerialFrameCodec.wrapTxFrame(frame)
        writeMutex.withLock {
            val out = output ?: throw IllegalStateException("TCP not connected")
            withContext(Dispatchers.IO) {
                out.write(wrapped)
                out.flush()
            }
        }
    }
}
