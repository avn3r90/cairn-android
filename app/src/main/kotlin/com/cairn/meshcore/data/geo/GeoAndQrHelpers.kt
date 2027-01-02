package com.cairn.meshcore.data.geo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import com.cairn.meshcore.data.local.ContactEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object GeoHelpers {
    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun formatDistance(meters: Double): String =
        if (meters < 1000.0) "${meters.toInt()} m" else "${"%.1f".format(java.util.Locale.US, meters / 1000.0)} km"

    fun formatRelativeTime(epochSec: Long, isPolish: Boolean, nowSec: Long = System.currentTimeMillis() / 1000L): String {
        if (epochSec <= 0L) return if (isPolish) "brak" else "never"
        val diff = (nowSec - epochSec).coerceAtLeast(0L)
        return when {
            diff < 60L -> if (isPolish) "${diff}s temu" else "${diff}s ago"
            diff < 3600L -> if (isPolish) "${diff / 60}m temu" else "${diff / 60}m ago"
            diff < 86400L -> if (isPolish) "${diff / 3600}h temu" else "${diff / 3600}h ago"
            else -> if (isPolish) "${diff / 86400}d temu" else "${diff / 86400}d ago"
        }
    }

    fun resolveContactLastSeen(
        node: ContactEntity,
        nowSec: Long = System.currentTimeMillis() / 1000L
    ): Long {
        val adv = if (node.lastAdvertTimestamp > 0L) minOf(node.lastAdvertTimestamp, nowSec) else 0L
        val mod = if (node.lastModified > 0L) minOf(node.lastModified, nowSec) else 0L
        return maxOf(adv, mod)
    }

    fun formatContactLastSeen(
        epochSec: Long,
        isPolish: Boolean,
        nowSec: Long = System.currentTimeMillis() / 1000L
    ): String {
        if (epochSec <= 0L) return if (isPolish) "brak" else "never"
        val diff = nowSec - epochSec
        return when {
            diff < 300L -> if (isPolish) "teraz" else "now"
            diff < 3600L -> if (isPolish) "${diff / 60}m temu" else "${diff / 60}m ago"
            diff < 86400L -> if (isPolish) "${diff / 3600}h temu" else "${diff / 3600}h ago"
            else -> if (isPolish) "${diff / 86400}d temu" else "${diff / 86400}d ago"
        }
    }

    private fun pickBestHopContact(
        prefix: String,
        allContacts: List<ContactEntity>,
        anchorLat: Double?,
        anchorLon: Double?
    ): ContactEntity? {
        val candidates = allContacts.filter { it.publicKeyHex.startsWith(prefix, ignoreCase = true) }
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        return candidates.minWithOrNull(
            compareBy<ContactEntity>(
                { if (it.typeCode == 2 || it.typeCode == 3) 0 else 1 }, // Repeater / Room first
                { if (it.latitude != null && it.longitude != null) 0 else 1 },
                {
                    if (anchorLat != null && anchorLon != null && it.latitude != null && it.longitude != null) {
                        haversineMeters(anchorLat, anchorLon, it.latitude, it.longitude)
                    } else {
                        Double.MAX_VALUE
                    }
                }
            )
        )
    }

    /**
     * Resolves outPathHex hop prefixes to known contacts (matching 1B, 2B, or 3B prefixes).
     */
    fun resolvePathHops(
        contact: ContactEntity,
        allContacts: List<ContactEntity>,
        anchorLat: Double? = contact.latitude,
        anchorLon: Double? = contact.longitude
    ): List<Pair<String, ContactEntity?>> {
        if (contact.outPathLen == 0xFF || contact.outPathLen == 0 || contact.outPathHex.isBlank()) {
            return emptyList()
        }
        val hopCount = contact.outPathLen and 63
        if (hopCount <= 0) return emptyList()
        val hex = contact.outPathHex.lowercase()
        val widthBytes = (((contact.outPathLen and 0xC0) ushr 6) + 1).coerceIn(1, 3)
        val hashChars = widthBytes * 2
        val result = mutableListOf<Pair<String, ContactEntity?>>()
        var curLat = anchorLat
        var curLon = anchorLon
        for (i in 0 until hopCount) {
            val start = i * hashChars
            if (start + hashChars > hex.length) break
            val prefix = hex.substring(start, start + hashChars)
            val matched = pickBestHopContact(prefix, allContacts, curLat, curLon)
            if (matched?.latitude != null && matched.longitude != null) {
                curLat = matched.latitude
                curLon = matched.longitude
            }
            result.add(prefix.uppercase() to matched)
        }
        return result
    }

    /**
     * Resolves any raw packet pathHex given explicit pathHashBytes (1, 2, or 3).
     */
    fun resolveRawPathHops(
        pathHex: String,
        pathHashBytes: Int,
        allContacts: List<ContactEntity>,
        anchorLat: Double? = null,
        anchorLon: Double? = null
    ): List<Pair<String, ContactEntity?>> {
        val clean = pathHex.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        val width = (pathHashBytes.coerceIn(1, 3)) * 2
        val result = mutableListOf<Pair<String, ContactEntity?>>()
        var curLat = anchorLat
        var curLon = anchorLon
        var i = 0
        while (i + width <= clean.length) {
            val prefix = clean.substring(i, i + width)
            val matched = pickBestHopContact(prefix, allContacts, curLat, curLon)
            if (matched?.latitude != null && matched.longitude != null) {
                curLat = matched.latitude
                curLon = matched.longitude
            }
            result.add(prefix.uppercase() to matched)
            i += width
        }
        return result
    }

    /**
     * Formats path as "rpt1 > rpt2 > rpt3" using known contact names or hex prefixes.
     */
    fun formatRouteReadable(
        pathHex: String,
        pathHashBytes: Int,
        allContacts: List<ContactEntity>
    ): String {
        val hops = resolveRawPathHops(pathHex, pathHashBytes, allContacts)
        return hops.joinToString(" > ") { (prefix, contact) -> contact?.name ?: prefix }
    }

    fun formatRouteHashes(
        pathHex: String,
        pathHashBytes: Int
    ): String {
        val hexCharsPerHop = (pathHashBytes.coerceIn(1, 3)) * 2
        val clean = pathHex.trim().lowercase()
        if (clean.length < hexCharsPerHop) return ""
        return clean.chunked(hexCharsPerHop)
            .filter { it.length == hexCharsPerHop }
            .joinToString(" > ")
    }

    @SuppressLint("MissingPermission")
    fun readLastKnownPhoneGps(context: Context): Pair<Double, Double>? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (loc != null) return loc.latitude to loc.longitude
        }
        return null
    }

    /**
     * Offsets [lat]/[lon] randomly within a circle of [radiusMeters] (0 = exact).
     */
    fun fuzzLocationMeters(
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        angleRad: Double = Random.nextDouble(0.0, 2.0 * Math.PI),
        radialFraction: Double = sqrt(Random.nextDouble())
    ): Pair<Double, Double> {
        if (radiusMeters <= 0) return lat to lon
        val dist = radiusMeters.toDouble() * radialFraction.coerceIn(0.0, 1.0)
        val metersPerDegLat = 111_320.0
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.01)
        val dLat = (dist * cos(angleRad)) / metersPerDegLat
        val dLon = (dist * sin(angleRad)) / (metersPerDegLat * cosLat)
        val fuzzedLat = (lat + dLat).coerceIn(-90.0, 90.0)
        var fuzzedLon = lon + dLon
        while (fuzzedLon > 180.0) fuzzedLon -= 360.0
        while (fuzzedLon < -180.0) fuzzedLon += 360.0
        return fuzzedLat to fuzzedLon
    }

    @Suppress("DEPRECATION")
    suspend fun geocodeAddress(context: Context, query: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext null

        val fromAndroid = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val list = Geocoder(context, Locale.getDefault()).getFromLocationName(clean, 1)
            list?.firstOrNull()?.let { it.latitude to it.longitude }
        }.getOrNull()
        if (fromAndroid != null) return@withContext fromAndroid

        // Fallback to OpenStreetMap Nominatim when platform Geocoder is unavailable
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "CoreField-Android")
            }
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONArray(body)
                if (arr.length() == 0) return@runCatching null
                val first = arr.getJSONObject(0)
                val lat = first.optString("lat").toDoubleOrNull() ?: return@runCatching null
                val lon = first.optString("lon").toDoubleOrNull() ?: return@runCatching null
                lat to lon
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

/**
 * Pure Kotlin QR Code generator (Byte mode, ECC-L, versions 1..10, up to 271 UTF-8 bytes).
 * Zero external dependencies.
 */
object QrCodeMatrix {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val numBlocksG1: Int,
        val dataPerBlockG1: Int,
        val numBlocksG2: Int,
        val dataPerBlockG2: Int,
        val alignCoords: IntArray
    ) {
        val dataCapacity: Int get() = numBlocksG1 * dataPerBlockG1 + numBlocksG2 * dataPerBlockG2
    }

    private val versions = listOf(
        VersionSpec(1, 26, 7, 1, 19, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 10, 1, 34, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 55, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 80, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 108, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 68, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 78, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 97, 0, 0, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 116, 0, 0, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 2, 68, 2, 69, intArrayOf(6, 28, 50))
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsCompute(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val res = IntArray(ecLen)
        for (b in data) {
            val factor = b xor res[0]
            System.arraycopy(res, 1, res, 0, ecLen - 1)
            res[ecLen - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecLen) {
                    res[j] = res[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return res
    }

    fun encode(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = versions.firstOrNull { spec ->
            val headerBits = 4 + (if (spec.version < 10) 8 else 16)
            (headerBits + rawBytes.size * 8 + 4 + 7) / 8 <= spec.dataCapacity
        } ?: versions.last()

        val maxBytes = spec.dataCapacity - if (spec.version < 10) 2 else 3
        val bytes = if (rawBytes.size > maxBytes) rawBytes.copyOf(maxBytes) else rawBytes

        val bits = ArrayList<Int>(spec.dataCapacity * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        pushBits(0b0100, 4) // Byte mode
        pushBits(bytes.size, if (spec.version < 10) 8 else 16)
        for (b in bytes) pushBits(b.toInt() and 0xFF, 8)
        val capBits = spec.dataCapacity * 8
        val term = minOf(4, capBits - bits.size)
        pushBits(0, term)
        while (bits.size % 8 != 0) bits.add(0)
        var padIdx = 0
        while (bits.size < capBits) {
            pushBits(if (padIdx % 2 == 0) 0xEC else 0x11, 8)
            padIdx++
        }

        val dataCw = IntArray(spec.dataCapacity) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            v
        }

        val blocks = mutableListOf<IntArray>()
        val ecs = mutableListOf<IntArray>()
        var offset = 0
        repeat(spec.numBlocksG1) {
            val blk = dataCw.copyOfRange(offset, offset + spec.dataPerBlockG1)
            blocks.add(blk)
            ecs.add(rsCompute(blk, spec.ecPerBlock))
            offset += spec.dataPerBlockG1
        }
        repeat(spec.numBlocksG2) {
            val blk = dataCw.copyOfRange(offset, offset + spec.dataPerBlockG2)
            blocks.add(blk)
            ecs.add(rsCompute(blk, spec.ecPerBlock))
            offset += spec.dataPerBlockG2
        }

        val finalBytes = ArrayList<Int>(spec.totalCodewords)
        val maxDataLen = maxOf(spec.dataPerBlockG1, spec.dataPerBlockG2)
        for (i in 0 until maxDataLen) {
            for (blk in blocks) if (i < blk.size) finalBytes.add(blk[i])
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecs) finalBytes.add(ec[i])
        }

        val size = spec.version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, v: Boolean) {
            modules[r][c] = v
            isFunc[r][c] = true
        }

        fun drawFinder(top: Int, left: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val rr = top + dy
                    val cc = left + dx
                    if (rr in 0 until size && cc in 0 until size) {
                        val on = dy in 0..6 && dx in 0..6 && (
                            dy == 0 || dy == 6 || dx == 0 || dx == 6 || (dy in 2..4 && dx in 2..4)
                        )
                        setFunc(rr, cc, on)
                    }
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        for (i in 8 until size - 8) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }
        setFunc(size - 8, 8, true)

        val align = spec.alignCoords
        for (ay in align) {
            for (ax in align) {
                val overlapsFinder = (ay < 9 && ax < 9) || (ay < 9 && ax > size - 10) || (ay > size - 10 && ax < 9)
                if (!overlapsFinder) {
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val on = maxOf(kotlin.math.abs(dy), kotlin.math.abs(dx)) != 1
                            setFunc(ay + dy, ax + dx, on)
                        }
                    }
                }
            }
        }

        // Reserve format areas
        for (i in 0..8) {
            if (i != 6) {
                isFunc[8][i] = true
                isFunc[i][8] = true
            }
        }
        for (i in 0..7) {
            isFunc[8][size - 1 - i] = true
            isFunc[size - 1 - i][8] = true
        }
        if (spec.version >= 7) {
            var rem = spec.version
            for (i in 0..5) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            val vBits = (spec.version shl 12) or rem
            for (i in 0 until 18) {
                val bit = ((vBits ushr i) and 1) != 0
                val a = size - 11 + i % 3
                val b = i / 3
                setFunc(a, b, bit)
                setFunc(b, a, bit)
            }
        }

        // Place data bits
        var bitIdx = 0
        val totalBits = finalBytes.size * 8
        var up = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (up) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunc[r][c]) {
                        val bit = if (bitIdx < totalBits) {
                            ((finalBytes[bitIdx / 8] ushr (7 - (bitIdx % 8))) and 1) != 0
                        } else false
                        modules[r][c] = bit
                        bitIdx++
                    }
                }
            }
            up = !up
            col -= 2
        }

        // Apply mask 0 ((r + c) % 2 == 0) and write format bits for ECC-L (01) + mask 0 (000)
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunc[r][c] && (r + c) % 2 == 0) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }

        val dataFormat = (0b01 shl 3) or 0 // ECC-L, mask 0
        var rem = dataFormat
        for (i in 0 until 10) rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        val fmtBits = ((dataFormat shl 10) or rem) xor 0x5412
        for (i in 0..5) {
            val bit = ((fmtBits ushr i) and 1) != 0
            modules[8][i] = bit
            modules[size - 1 - i][8] = bit
        }
        val b6 = ((fmtBits ushr 6) and 1) != 0
        modules[8][7] = b6
        modules[size - 7][8] = b6
        val b7 = ((fmtBits ushr 7) and 1) != 0
        modules[8][8] = b7
        modules[8][size - 8] = b7
        val b8 = ((fmtBits ushr 8) and 1) != 0
        modules[7][8] = b8
        modules[8][size - 7] = b8
        for (i in 9..14) {
            val bit = ((fmtBits ushr i) and 1) != 0
            modules[14 - i][8] = bit
            modules[8][size - 15 + i] = bit
        }

        return modules
    }
}

object ChannelQrCodec {
    /**
     * Official MeshCore channel URI format:
     * meshcore://channel/add?name=<url-encoded>&secret=<32-char lowercase hex>
     */
    fun encodeChannelUri(name: String, secretHex: String): String {
        val cleanName = java.net.URLEncoder.encode(name.trim(), Charsets.UTF_8.name())
            .replace("+", "%20")
        val cleanSecret = secretHex.trim().lowercase()
        return "meshcore://channel/add?name=$cleanName&secret=$cleanSecret"
    }

    /**
     * Parses a meshcore://channel/add?name=...&secret=... URI.
     * Returns (channelName, 16-byte secret) or null if invalid.
     */
    fun parseChannelUri(raw: String): Pair<String, ByteArray>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("meshcore://", ignoreCase = true)) return null
        val qIdx = trimmed.indexOf('?')
        if (qIdx < 0) return null
        val prefix = trimmed.substring(0, qIdx).lowercase().trimEnd('/')
        if (!prefix.endsWith("/channel/add") && !prefix.endsWith("channel/add")) return null

        val params = mutableMapOf<String, String>()
        trimmed.substring(qIdx + 1)
            .split('&')
            .forEach { pair ->
                val eqIdx = pair.indexOf('=')
                if (eqIdx > 0) {
                    val k = pair.substring(0, eqIdx).trim().lowercase()
                    val v = runCatching {
                        java.net.URLDecoder.decode(pair.substring(eqIdx + 1).replace("+", "%2B"), Charsets.UTF_8.name())
                    }.getOrDefault(pair.substring(eqIdx + 1))
                    params[k] = v
                }
            }

        val name = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val secretHex = params["secret"]?.trim()?.lowercase()?.replace(" ", "").orEmpty()
        if (secretHex.length != 32 || !secretHex.all { it in '0'..'9' || it in 'a'..'f' }) return null

        val secretBytes = ByteArray(16) { i ->
            secretHex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return name to secretBytes
    }
}
