package com.cairn.meshcore.protocol

data class LppReading(
    val channel: Int,
    val typeCode: Int,
    val label: String,
    val valueText: String
)

data class RepeaterStatus(
    val batteryMv: Int,
    val txQueueLen: Int,
    val noiseFloorDbm: Int,
    val lastRssiDbm: Int,
    val nbRecv: Long,
    val nbSent: Long,
    val airtimeSec: Long,
    val uptimeSec: Long,
    val sentFlood: Long,
    val sentDirect: Long,
    val recvFlood: Long,
    val recvDirect: Long,
    val errEvents: Int,
    val lastSnrDb: Double,
    val directDups: Int,
    val floodDups: Int
)

object TelemetryDecoders {

    fun decodeRepeaterStatus(bytes: ByteArray): RepeaterStatus? {
        if (bytes.size < 44) return null
        val r = BufferReader(bytes)
        return RepeaterStatus(
            batteryMv = r.readUInt16LE(),
            txQueueLen = r.readUInt16LE(),
            noiseFloorDbm = r.readInt16LE(),
            lastRssiDbm = r.readInt16LE(),
            nbRecv = r.readUInt32LE(),
            nbSent = r.readUInt32LE(),
            airtimeSec = r.readUInt32LE(),
            uptimeSec = r.readUInt32LE(),
            sentFlood = r.readUInt32LE(),
            sentDirect = r.readUInt32LE(),
            recvFlood = r.readUInt32LE(),
            recvDirect = r.readUInt32LE(),
            errEvents = r.readUInt16LE(),
            lastSnrDb = r.readInt16LE() / 4.0,
            directDups = r.readUInt16LE(),
            floodDups = r.readUInt16LE()
        )
    }

    fun decodeCayenneLpp(payload: ByteArray): List<LppReading> {
        val out = mutableListOf<LppReading>()
        var i = 0
        while (i + 2 <= payload.size) {
            val ch = payload[i].toInt() and 0xFF
            val type = payload[i + 1].toInt() and 0xFF
            i += 2
            when (type) {
                0x00 -> { // Digital Input (1B)
                    if (i + 1 > payload.size) break
                    val v = payload[i].toInt() and 0xFF
                    out.add(LppReading(ch, type, "Digital In", "$v"))
                    i += 1
                }
                0x01 -> { // Digital Output (1B)
                    if (i + 1 > payload.size) break
                    val v = payload[i].toInt() and 0xFF
                    out.add(LppReading(ch, type, "Digital Out", "$v"))
                    i += 1
                }
                0x02 -> { // Analog Input (2B, signed 0.01)
                    if (i + 2 > payload.size) break
                    val raw = ((payload[i].toInt() shl 8) or (payload[i + 1].toInt() and 0xFF)).toShort()
                    out.add(LppReading(ch, type, "Analog", "${"%.2f".format(java.util.Locale.US, raw / 100.0)}"))
                    i += 2
                }
                0x65 -> { // Illuminance (2B, unsigned 1 lux)
                    if (i + 2 > payload.size) break
                    val raw = ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
                    out.add(LppReading(ch, type, "Light", "$raw lx"))
                    i += 2
                }
                0x67 -> { // Temperature (2B, signed 0.1 C)
                    if (i + 2 > payload.size) break
                    val raw = ((payload[i].toInt() shl 8) or (payload[i + 1].toInt() and 0xFF)).toShort()
                    out.add(LppReading(ch, type, "Temp", "${"%.1f".format(java.util.Locale.US, raw / 10.0)} °C"))
                    i += 2
                }
                0x68 -> { // Humidity (1B, unsigned 0.5%)
                    if (i + 1 > payload.size) break
                    val raw = (payload[i].toInt() and 0xFF) * 0.5
                    out.add(LppReading(ch, type, "Humidity", "${"%.1f".format(java.util.Locale.US, raw)} %"))
                    i += 1
                }
                0x73 -> { // Barometer (2B, unsigned 0.1 hPa)
                    if (i + 2 > payload.size) break
                    val raw = ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
                    out.add(LppReading(ch, type, "Pressure", "${"%.1f".format(java.util.Locale.US, raw / 10.0)} hPa"))
                    i += 2
                }
                0x74 -> { // Voltage (2B, unsigned 0.01 V)
                    if (i + 2 > payload.size) break
                    val raw = ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
                    out.add(LppReading(ch, type, "Voltage", "${"%.2f".format(java.util.Locale.US, raw / 100.0)} V"))
                    i += 2
                }
                0x88 -> { // GPS Location (9B: 3B lat, 3B lon, 3B alt)
                    if (i + 9 > payload.size) break
                    fun read24Signed(off: Int): Int {
                        var v = ((payload[off].toInt() and 0xFF) shl 16) or
                            ((payload[off + 1].toInt() and 0xFF) shl 8) or
                            (payload[off + 2].toInt() and 0xFF)
                        if ((v and 0x800000) != 0) v = v or -0x1000000
                        return v
                    }
                    val lat = read24Signed(i) / 10_000.0
                    val lon = read24Signed(i + 3) / 10_000.0
                    val alt = read24Signed(i + 6) / 100.0
                    out.add(
                        LppReading(
                            ch,
                            type,
                            "GPS",
                            "${"%.4f".format(java.util.Locale.US, lat)}, ${"%.4f".format(java.util.Locale.US, lon)} (${alt.toInt()} m)"
                        )
                    )
                    i += 9
                }
                else -> break
            }
        }
        return out
    }
}
