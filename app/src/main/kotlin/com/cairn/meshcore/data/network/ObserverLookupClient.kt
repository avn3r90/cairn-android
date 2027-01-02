package com.cairn.meshcore.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ObserverEntry(
    val observerName: String,
    val observerId: String? = null,
    val observerIata: String? = null,
    val rssi: Double? = null,
    val snr: Double? = null,
    val pathSummary: String? = null,
    val pathHashes: List<String> = emptyList(),
    val resolvedPubKeys: List<String?> = emptyList(),
    val direction: String? = null,
    val timestamp: String? = null
)

data class ObserverLookupData(
    val sourceUrl: String,
    val sourceLabel: String,
    val usedFallback: Boolean,
    val packetHash: String,
    val observationCount: Int,
    val uniqueObserverCount: Int = 0,
    val uniqueRepeaterCount: Int = 0,
    val scopeName: String? = null,
    val firstSeen: String? = null,
    val latestSeen: String? = null,
    val observations: List<ObserverEntry> = emptyList()
)

sealed interface ObserverLookupResult {
    data class Success(val data: ObserverLookupData) : ObserverLookupResult
    data class NotFound(val checkedSources: List<String>) : ObserverLookupResult
    data class Error(val message: String, val checkedSources: List<String>) : ObserverLookupResult
}

object ObserverLookupClient {
    const val DEFAULT_TIMEOUT_MS = 6_000

    suspend fun lookupPacket(
        packetHashHex: String,
        primaryUrl: String,
        fallbackEnabled: Boolean,
        fallbackUrl: String,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): ObserverLookupResult = withContext(Dispatchers.IO) {
        val hash = packetHashHex.trim().lowercase()
        if (hash.isEmpty() || !hash.all { it in '0'..'9' || it in 'a'..'f' }) {
            return@withContext ObserverLookupResult.Error(
                message = "Invalid packet hash",
                checkedSources = emptyList()
            )
        }

        val cleanPrimary = normalizeBaseUrl(primaryUrl)
        val cleanFallback = normalizeBaseUrl(fallbackUrl)
        val candidates = buildList {
            if (cleanPrimary.isNotEmpty()) {
                add(Triple(cleanPrimary, hostLabel(cleanPrimary), false))
            }
            if (fallbackEnabled && cleanFallback.isNotEmpty() && cleanFallback != cleanPrimary) {
                add(Triple(cleanFallback, "liteScope · ${hostLabel(cleanFallback)}", true))
            }
        }

        if (candidates.isEmpty()) {
            return@withContext ObserverLookupResult.Error(
                message = "No observer API URL configured",
                checkedSources = emptyList()
            )
        }

        val checked = mutableListOf<String>()
        var lastError: String? = null
        var sawNotFound = false

        for ((baseUrl, label, isFallback) in candidates) {
            checked.add(label)
            when (val res = fetchSingle(baseUrl, label, isFallback, hash, timeoutMs)) {
                is FetchOutcome.Ok -> return@withContext ObserverLookupResult.Success(res.data)
                FetchOutcome.NotFound -> sawNotFound = true
                is FetchOutcome.Failed -> lastError = "$label: ${res.reason}"
            }
        }

        if (lastError != null && !sawNotFound) {
            ObserverLookupResult.Error(lastError, checked)
        } else if (sawNotFound && lastError == null) {
            ObserverLookupResult.NotFound(checked)
        } else {
            // One source returned 404 and another failed with a network/HTTP error
            ObserverLookupResult.Error(lastError ?: "Not found", checked)
        }
    }

    internal fun normalizeBaseUrl(raw: String): String {
        return raw.trim().trimEnd('/')
    }

    internal fun hostLabel(baseUrl: String): String {
        return baseUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .ifBlank { baseUrl }
    }

    private sealed interface FetchOutcome {
        data class Ok(val data: ObserverLookupData) : FetchOutcome
        data object NotFound : FetchOutcome
        data class Failed(val reason: String) : FetchOutcome
    }

    private fun fetchSingle(
        baseUrl: String,
        label: String,
        isFallback: Boolean,
        hash: String,
        timeoutMs: Int
    ): FetchOutcome {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("$baseUrl/api/packets/$hash")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CoreField-Android")
            }
            val code = conn.responseCode
            when {
                code == HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val parsed = parseResponse(
                        json = body,
                        sourceUrl = baseUrl,
                        sourceLabel = label,
                        usedFallback = isFallback,
                        requestedHash = hash
                    )
                    FetchOutcome.Ok(parsed)
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> FetchOutcome.NotFound
                else -> FetchOutcome.Failed("HTTP $code")
            }
        } catch (e: IOException) {
            FetchOutcome.Failed(e.message ?: "Network error")
        } catch (e: Exception) {
            FetchOutcome.Failed(e.message ?: "Parse error")
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseResponse(
        json: String,
        sourceUrl: String,
        sourceLabel: String,
        usedFallback: Boolean,
        requestedHash: String
    ): ObserverLookupData {
        val root = JSONObject(json)
        val packetObj = root.optJSONObject("packet") ?: root

        val observationsArr = root.optJSONArray("observations")
            ?: packetObj.optJSONArray("observations")
            ?: JSONArray()

        val observations = buildList {
            for (i in 0 until observationsArr.length()) {
                val obj = observationsArr.optJSONObject(i) ?: continue
                val name = obj.optStringOrNull("observer_name")
                    ?: obj.optStringOrNull("observerName")
                    ?: obj.optStringOrNull("observer")
                    ?: obj.optStringOrNull("name")
                    ?: "Observer #${i + 1}"
                val observerId = obj.optStringOrNull("observer_id")
                    ?: obj.optStringOrNull("observerId")
                val iata = obj.optStringOrNull("observer_iata")
                    ?: obj.optStringOrNull("observerIata")
                val rssi = obj.optDoubleOrNull("rssi")
                val snr = obj.optDoubleOrNull("snr")
                val pathRaw = obj.optStringOrNull("path_json")
                    ?: obj.optStringOrNull("pathJson")
                val pathHashes = parsePathHashes(pathRaw)
                val resolvedArr = obj.optJSONArray("resolved_path")
                val resolvedPubKeys = parseResolvedPubKeys(resolvedArr)
                val pathSummary = formatPath(resolvedArr, pathHashes, pathRaw)
                val direction = obj.optStringOrNull("direction")
                val timestamp = obj.optStringOrNull("timestamp")
                add(
                    ObserverEntry(
                        observerName = name,
                        observerId = observerId,
                        observerIata = iata,
                        rssi = rssi,
                        snr = snr,
                        pathSummary = pathSummary,
                        pathHashes = pathHashes,
                        resolvedPubKeys = resolvedPubKeys,
                        direction = direction,
                        timestamp = timestamp
                    )
                )
            }
        }

        val count = when {
            packetObj.has("observation_count") && !packetObj.isNull("observation_count") ->
                packetObj.optInt("observation_count", observations.size)
            packetObj.has("obsCount") && !packetObj.isNull("obsCount") ->
                packetObj.optInt("obsCount", observations.size)
            else -> observations.size
        }

        val uniqueObserverCount = observations
            .map { (it.observerId?.takeIf { id -> id.isNotBlank() } ?: it.observerName).lowercase() }
            .distinct()
            .size

        val uniqueRepeaterHashes = mutableSetOf<String>()
        observations.forEach { obs ->
            obs.pathHashes.forEach { h -> uniqueRepeaterHashes.add(h.uppercase()) }
        }
        if (uniqueRepeaterHashes.isEmpty()) {
            val topPath = root.optJSONArray("path")
            if (topPath != null) {
                for (i in 0 until topPath.length()) {
                    val h = topPath.optString(i).trim()
                    if (h.isNotEmpty() && !h.equals("null", ignoreCase = true)) {
                        uniqueRepeaterHashes.add(h.uppercase())
                    }
                }
            }
        }

        val scopeName = packetObj.optStringOrNull("scope_name")
            ?: packetObj.optJSONArray("regions")?.let { arr ->
                (0 until arr.length())
                    .mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() && s != "null" } }
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(", ")
            }

        return ObserverLookupData(
            sourceUrl = sourceUrl,
            sourceLabel = sourceLabel,
            usedFallback = usedFallback,
            packetHash = packetObj.optStringOrNull("hash") ?: requestedHash,
            observationCount = count.coerceAtLeast(0),
            uniqueObserverCount = uniqueObserverCount,
            uniqueRepeaterCount = uniqueRepeaterHashes.size,
            scopeName = scopeName,
            firstSeen = packetObj.optStringOrNull("first_seen") ?: packetObj.optStringOrNull("firstSeen"),
            latestSeen = packetObj.optStringOrNull("latest_seen")
                ?: packetObj.optStringOrNull("latestSeen")
                ?: observations.lastOrNull()?.timestamp,
            observations = observations
        )
    }

    private fun parsePathHashes(pathJson: String?): List<String> {
        if (pathJson.isNullOrBlank()) return emptyList()
        val trimmed = pathJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val arr = runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val h = arr.optString(i).trim()
                if (h.isNotEmpty() && !h.equals("null", ignoreCase = true)) {
                    add(h)
                }
            }
        }
    }

    private fun parseResolvedPubKeys(resolvedPath: JSONArray?): List<String?> {
        if (resolvedPath == null || resolvedPath.length() == 0) return emptyList()
        return buildList {
            for (i in 0 until resolvedPath.length()) {
                if (resolvedPath.isNull(i)) {
                    add(null)
                    continue
                }
                val item = resolvedPath.opt(i)
                when (item) {
                    is String -> {
                        val clean = item.trim().lowercase()
                        if (clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' }) {
                            add(clean)
                        } else {
                            add(null)
                        }
                    }
                    else -> add(null)
                }
            }
        }
    }

    private fun formatPath(
        resolvedPath: JSONArray?,
        pathHashes: List<String>,
        pathJson: String?
    ): String? {
        if (resolvedPath != null && resolvedPath.length() > 0) {
            val hasNamedObjects = (0 until resolvedPath.length()).any { i ->
                val item = resolvedPath.opt(i)
                item is JSONObject && item.optStringOrNull("name") != null
            }
            if (hasNamedObjects) {
                val parts = buildList {
                    for (i in 0 until resolvedPath.length()) {
                        val item = resolvedPath.opt(i) ?: continue
                        val label = when (item) {
                            is JSONObject -> item.optStringOrNull("name")
                                ?: item.optStringOrNull("hash")
                                ?: item.optStringOrNull("prefix")
                            else -> item.toString().takeIf { it.isNotBlank() && it != "null" }
                        }
                        if (!label.isNullOrBlank()) add(label)
                    }
                }
                if (parts.isNotEmpty()) return parts.joinToString(" > ")
            }
        }
        if (pathHashes.isNotEmpty()) {
            return pathHashes.joinToString(" > ")
        }
        if (!pathJson.isNullOrBlank() && !pathJson.trim().startsWith("[")) {
            return pathJson.trim()
        }
        return null
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }
}
