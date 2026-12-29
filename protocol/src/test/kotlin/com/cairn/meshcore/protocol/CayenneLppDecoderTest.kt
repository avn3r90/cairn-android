package com.cairn.meshcore.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CayenneLppDecoderTest {

    @Test
    fun decodesVoltageTempHumidityBarometer() {
        val payload = byteArrayOf(
            0x01, 0x74, 0x01, 0x9C.toByte(), // ch1 Voltage 4.12 V
            0x02, 0x67, 0x00, 0x2D,          // ch2 Temp 4.5 °C
            0x03, 0x68, 0x9C.toByte(),       // ch3 Humidity 78.0 %
            0x04, 0x73, 0x1F, 0xBC.toByte()  // ch4 Pressure 812.4 hPa
        )
        val readings = TelemetryDecoders.decodeCayenneLpp(payload)
        assertEquals(4, readings.size)
        assertEquals("4.12 V", readings[0].valueText)
        assertEquals("4.5 °C", readings[1].valueText)
        assertEquals("78.0 %", readings[2].valueText)
        assertEquals("812.4 hPa", readings[3].valueText)
    }

    @Test
    fun decodesRepeaterStatusFrame() {
        val w = BufferWriter()
        w.writeUInt16LE(4120)
        w.writeUInt16LE(1)
        w.writeInt16LE(-114)
        w.writeInt16LE(-68)
        w.writeUInt32LE(100)
        w.writeUInt32LE(50)
        w.writeUInt32LE(120)
        w.writeUInt32LE(3600)
        w.writeUInt32LE(20)
        w.writeUInt32LE(30)
        w.writeUInt32LE(60)
        w.writeUInt32LE(40)
        w.writeUInt16LE(0)
        w.writeInt16LE(34)
        w.writeUInt16LE(2)
        w.writeUInt16LE(5)
        val status = TelemetryDecoders.decodeRepeaterStatus(w.toBytes())
        assertNotNull(status)
        assertEquals(4120, status!!.batteryMv)
        assertEquals(-114, status.noiseFloorDbm)
        assertEquals(8.5, status.lastSnrDb, 0.01)
    }
}
