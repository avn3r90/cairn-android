package com.cairn.meshcore.protocol

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class TransportType {
    BLE,
    USB_SERIAL,
    TCP_WIFI,
    DEMO
}

sealed interface TransportState {
    data object Disconnected : TransportState
    data class Connecting(val label: String) : TransportState
    data class Connected(val label: String) : TransportState
    data class Error(val message: String, val cause: Throwable? = null) : TransportState
}

/**
 * Common transport abstraction for BLE (Nordic UART), USB Serial, TCP/Wi-Fi, and Demo mode.
 */
interface RadioTransport {
    val transportType: TransportType
    val connectionState: StateFlow<TransportState>
    val incomingFrames: Flow<ByteArray>

    suspend fun connect()
    suspend fun disconnect()
    suspend fun sendFrame(frame: ByteArray)
}
