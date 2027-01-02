package com.cairn.meshcore

import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.geo.QrCodeMatrix
import com.cairn.meshcore.data.local.ContactEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoAndQrHelpersTest {

    @Test
    fun haversineCalculatesExpectedDistanceInTatras() {
        // Zakopane -> Giewont ~5.5 km
        val dist = GeoHelpers.haversineMeters(49.2992, 19.9496, 49.2510, 19.9340)
        assertTrue("Expected ~5.5km, got $dist", dist in 5000.0..6000.0)
        assertEquals("5.5 km", GeoHelpers.formatDistance(5480.0))
        assertEquals("420 m", GeoHelpers.formatDistance(420.0))
    }

    @Test
    fun resolvePathHopsMatchesKnownContactsByPrefix() {
        val rpt = ContactEntity(
            publicKeyHex = "4e" + "00".repeat(31),
            prefixHex = "4e0000000000",
            name = "RPT-Giewont",
            typeCode = 2,
            flags = 0,
            outPathLen = 0,
            outPathHex = "",
            lastAdvertTimestamp = 0L,
            latitude = 49.251,
            longitude = 19.934,
            lastModified = 0L
        )
        val bob = ContactEntity(
            publicKeyHex = "10" + "00".repeat(31),
            prefixHex = "100000000000",
            name = "Bob",
            typeCode = 1,
            flags = 0,
            outPathLen = 2,
            outPathHex = "4ea1",
            lastAdvertTimestamp = 0L,
            latitude = 49.285,
            longitude = 19.961,
            lastModified = 0L
        )
        val hops = GeoHelpers.resolvePathHops(bob, listOf(rpt, bob))
        assertEquals(2, hops.size)
        assertEquals("4E", hops[0].first)
        assertEquals("RPT-Giewont", hops[0].second?.name)
        assertEquals("A1", hops[1].first)
        assertEquals(null, hops[1].second)
    }

    @Test
    fun qrCodeMatrixGeneratesValidFinderPatternsAndSize() {
        val matrix = QrCodeMatrix.encode("meshcore://0102030405060708")
        val size = matrix.size
        assertTrue("QR size should be >= 21 and 4n+17, got $size", size >= 21 && (size - 17) % 4 == 0)
        // Top-left finder corners + center
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[3][3])
        // Dark module at (size - 8, 8)
        assertTrue(matrix[size - 8][8])
    }

    @Test
    fun formatRouteReadableFormatsWithArrowsFor1BAnd2B() {
        val rpt = ContactEntity(
            publicKeyHex = "4e30" + "00".repeat(30),
            prefixHex = "4e3000000000",
            name = "RPT-Giewont",
            typeCode = 2,
            flags = 0,
            outPathLen = 0,
            outPathHex = "",
            lastAdvertTimestamp = 0L,
            latitude = null,
            longitude = null,
            lastModified = 0L
        )
        assertEquals("RPT-Giewont > A1", GeoHelpers.formatRouteReadable("4ea1", 1, listOf(rpt)))
        assertEquals("RPT-Giewont > BEEF", GeoHelpers.formatRouteReadable("4e30beef", 2, listOf(rpt)))
    }

    @Test
    fun fuzzLocationMetersRespectsRadius() {
        val lat = 52.2297
        val lon = 21.0122
        val exact = GeoHelpers.fuzzLocationMeters(lat, lon, 0)
        assertEquals(lat, exact.first, 1e-9)
        assertEquals(lon, exact.second, 1e-9)

        for (radius in listOf(50, 500, 3000)) {
            val fuzzed = GeoHelpers.fuzzLocationMeters(
                lat = lat,
                lon = lon,
                radiusMeters = radius,
                angleRad = 0.7,
                radialFraction = 1.0
            )
            val dist = GeoHelpers.haversineMeters(lat, lon, fuzzed.first, fuzzed.second)
            assertTrue("Expected distance <= $radius + 5 m, got $dist", dist <= radius + 5.0)
            assertTrue("Expected non-zero shift for radius $radius", dist > radius * 0.5)
        }
    }
}
