package com.cairn.meshcore

import com.cairn.meshcore.data.network.ObserverLookupClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ObserverLookupClientTest {

    @Test
    fun parseWrappedCoreScopeResponse() {
        val sample = """
            {
              "packet": {
                "hash": "3fcb1531775f598d",
                "observation_count": 2,
                "scope_name": "#pl-lu",
                "first_seen": "2026-12-29T20:00:00Z",
                "latest_seen": "2026-12-29T20:00:05Z"
              },
              "observations": [
                {
                  "observer_name": "WAW-Obs-1",
                  "observer_iata": "WAW",
                  "rssi": -92,
                  "snr": 6.5,
                  "path_json": "[\"ab42\",\"cd51\"]",
                  "direction": "rx",
                  "timestamp": "2026-12-29T20:00:01Z"
                },
                {
                  "observer_name": "LU-Obs-2",
                  "observer_iata": null,
                  "rssi": -108.5,
                  "snr": -2.0,
                  "resolved_path": [{"name": "RPT_Alfa"}, "ff11"],
                  "direction": "rx"
                }
              ]
            }
        """.trimIndent()

        val parsed = ObserverLookupClient.parseResponse(
            json = sample,
            sourceUrl = "https://mapa.routemeshcore.com",
            sourceLabel = "mapa.routemeshcore.com",
            usedFallback = false,
            requestedHash = "3fcb1531775f598d"
        )

        assertEquals("3fcb1531775f598d", parsed.packetHash)
        assertEquals(2, parsed.observationCount)
        assertEquals("#pl-lu", parsed.scopeName)
        assertFalse(parsed.usedFallback)
        assertEquals(2, parsed.observations.size)
        assertEquals("WAW-Obs-1", parsed.observations[0].observerName)
        assertEquals("WAW", parsed.observations[0].observerIata)
        assertEquals("ab42 > cd51", parsed.observations[0].pathSummary)
        assertEquals("RPT_Alfa > ff11", parsed.observations[1].pathSummary)
    }

    @Test
    fun parseLiteScopeCamelCaseResponse() {
        val sample = """
            {
              "id": 26571164,
              "hash": "27cf6051651ba4a0",
              "firstSeen": "2026-12-29T21:34:44Z",
              "obsCount": 1,
              "regions": ["GDN"],
              "observations": [
                {
                  "observerName": "GDY-Obs",
                  "observerIata": "GDN",
                  "rssi": -108,
                  "snr": -2.5,
                  "direction": "rx",
                  "pathJson": "[\"21A1\",\"E75E\"]",
                  "timestamp": "2026-12-29T21:34:44Z"
                },
                {
                  "observerName": "GDY-Obs",
                  "observerIata": "GDN",
                  "rssi": -111,
                  "snr": -7,
                  "direction": "rx",
                  "pathJson": "[\"21A1\",\"E75E\",\"86CB\"]",
                  "timestamp": "2026-12-29T21:34:46Z"
                }
              ]
            }
        """.trimIndent()

        val parsed = ObserverLookupClient.parseResponse(
            json = sample,
            sourceUrl = "https://litescope.riko.dev",
            sourceLabel = "liteScope · litescope.riko.dev",
            usedFallback = true,
            requestedHash = "27cf6051651ba4a0"
        )

        assertEquals("27cf6051651ba4a0", parsed.packetHash)
        assertEquals(1, parsed.observationCount)
        assertEquals("GDN", parsed.scopeName)
        assertTrue(parsed.usedFallback)
        assertEquals(2, parsed.observations.size)
        assertEquals("GDY-Obs", parsed.observations[0].observerName)
        assertEquals("GDN", parsed.observations[0].observerIata)
        assertEquals("21A1 > E75E", parsed.observations[0].pathSummary)
        assertEquals("2026-12-29T21:34:46Z", parsed.latestSeen)
    }

    @Test
    fun parseRealCoreScopeMultiObserverAndHexResolvedPath() {
        val sample = """
            {
              "packet": {
                "hash": "0b8b1f00525ed964",
                "observation_count": 3
              },
              "path": ["805E", "B66B", "989B"],
              "observation_count": 3,
              "observations": [
                {
                  "observer_id": "OBS_A",
                  "observer_name": "KRK Salwator",
                  "observer_iata": "KRK",
                  "rssi": -52,
                  "snr": 12.25,
                  "path_json": "[\"805E\",\"B66B\",\"989B\"]",
                  "resolved_path": [
                    null,
                    "b66b54a21d1248041bcf85082d0a9c61f37a5f2e0e16474bc713e8bfc0ad9a48",
                    "989bd16b3c0c51b3778c98b2f4e2122d9ba020cf162733453743ce23e3fc9f4d"
                  ]
                },
                {
                  "observer_id": "OBS_B",
                  "observer_name": "michalqba",
                  "observer_iata": "KRK",
                  "rssi": -76,
                  "snr": 2.25,
                  "path_json": "[\"805E\",\"B66B\",\"989B\",\"A4F2\"]",
                  "resolved_path": [null, "b66b54a21d1248041bcf85082d0a9c61f37a5f2e0e16474bc713e8bfc0ad9a48", null, null]
                },
                {
                  "observer_id": "OBS_B",
                  "observer_name": "michalqba",
                  "observer_iata": "KRK",
                  "rssi": -68,
                  "snr": 6.5,
                  "path_json": "[\"805E\",\"B66B\",\"989B\",\"4175\"]",
                  "resolved_path": [null, null, null, "41753bc3aeb7566408dbe447883ac17d5b9bd07a78b8bf5a0aa1ef74eafabdd2"]
                }
              ]
            }
        """.trimIndent()

        val parsed = ObserverLookupClient.parseResponse(
            json = sample,
            sourceUrl = "https://mapa.routemeshcore.com",
            sourceLabel = "mapa.routemeshcore.com",
            usedFallback = false,
            requestedHash = "0b8b1f00525ed964"
        )

        assertEquals(3, parsed.observationCount)
        assertEquals(2, parsed.uniqueObserverCount)
        assertEquals(5, parsed.uniqueRepeaterCount)
        assertEquals("805E > B66B > 989B", parsed.observations[0].pathSummary)
        assertEquals(
            "b66b54a21d1248041bcf85082d0a9c61f37a5f2e0e16474bc713e8bfc0ad9a48",
            parsed.observations[0].resolvedPubKeys[1]
        )
        assertEquals("805E > B66B > 989B > A4F2", parsed.observations[1].pathSummary)
    }

    @Test
    fun normalizeAndHostLabel() {
        assertEquals("https://mapa.routemeshcore.com", ObserverLookupClient.normalizeBaseUrl("  https://mapa.routemeshcore.com/// "))
        assertEquals("mapa.routemeshcore.com", ObserverLookupClient.hostLabel("https://mapa.routemeshcore.com"))
        assertTrue(ObserverLookupClient.hostLabel("http://100.64.0.10:8000").startsWith("100.64.0.10:8000"))
    }
}
