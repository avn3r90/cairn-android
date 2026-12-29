package com.cairn.meshcore.data.backup

import android.util.Base64
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.protocol.hexToBytes
import com.cairn.meshcore.protocol.toHex
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class BackupItemKind {
    IDENTITY_AND_KEY,
    RADIO_SETTINGS,
    LOCATION,
    CHANNELS,
    CONTACTS
}

data class ParsedBackup(
    val isEncrypted: Boolean = false,
    val isOfficialFormat: Boolean = false,
    val sourcePublicKeyHex: String = "",
    val nodeName: String? = null,
    val privateKey64: ByteArray? = null,
    val freqHz: Long? = null,
    val bwHz: Long? = null,
    val sf: Int? = null,
    val cr: Int? = null,
    val txPowerDbm: Int? = null,
    val pathHashWidth: Int? = null,
    val defaultFloodScope: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val channels: List<BackupChannel> = emptyList(),
    val contacts: List<BackupContact> = emptyList()
) {
    val availableKinds: Set<BackupItemKind>
        get() = buildSet {
            if (nodeName != null || privateKey64 != null) add(BackupItemKind.IDENTITY_AND_KEY)
            if (freqHz != null && bwHz != null && sf != null && cr != null) add(BackupItemKind.RADIO_SETTINGS)
            if (latitude != null && longitude != null) add(BackupItemKind.LOCATION)
            if (channels.isNotEmpty()) add(BackupItemKind.CHANNELS)
            if (contacts.isNotEmpty()) add(BackupItemKind.CONTACTS)
        }
}

data class BackupChannel(
    val index: Int,
    val name: String,
    val secret16: ByteArray
)

data class BackupContact(
    val publicKey32: ByteArray,
    val name: String,
    val typeCode: Int,
    val flags: Int,
    val outPathLen: Int,
    val outPathBytes: ByteArray,
    val lastAdvertSec: Long,
    val lastModifiedSec: Long,
    val latitude: Double?,
    val longitude: Double?
)

/**
 * Interoperable backup export/import compatible with both the official MeshCore
 * companion app JSON format and `meshcore-open` (`meshcore-open-backup` /
 * `meshcore-open-encrypted-backup` using PBKDF2-HMAC-SHA256 + AES-256-GCM).
 */
object BackupCodec {
    private const val BACKUP_VERSION = 1
    private const val PBKDF2_ITERATIONS = 310_000
    private const val FORMAT_PLAIN = "meshcore-open-backup"
    private const val FORMAT_ENCRYPTED = "meshcore-open-encrypted-backup"

    fun isEncryptedBackup(contents: String): Boolean {
        val obj = runCatching { JSONObject(contents) }.getOrNull() ?: return false
        return obj.optString("format") == FORMAT_ENCRYPTED
    }

    fun exportOfficialJson(
        selfInfo: SelfInfo,
        privateKey64: ByteArray?,
        channels: List<ChannelEntity>,
        contacts: List<ContactEntity>,
        included: Set<BackupItemKind>
    ): String {
        val root = JSONObject()
        if (BackupItemKind.IDENTITY_AND_KEY in included) {
            root.put("name", selfInfo.nodeName)
            root.put("public_key", selfInfo.publicKey.toHex().lowercase())
            if (privateKey64 != null && privateKey64.size == 64) {
                root.put("private_key", privateKey64.toHex().lowercase())
            }
        } else {
            root.put("public_key", selfInfo.publicKey.toHex().lowercase())
        }

        if (BackupItemKind.RADIO_SETTINGS in included) {
            val radio = JSONObject().apply {
                put("frequency", selfInfo.freqHz)
                put("bandwidth", selfInfo.bwHz)
                put("spreading_factor", selfInfo.sf)
                put("coding_rate", selfInfo.cr)
                put("tx_power", selfInfo.txPowerDbm)
            }
            root.put("radio_settings", radio)
        }

        if (BackupItemKind.LOCATION in included) {
            val pos = JSONObject().apply {
                put("latitude", selfInfo.latitude)
                put("longitude", selfInfo.longitude)
            }
            root.put("position_settings", pos)
        }

        if (BackupItemKind.CHANNELS in included && channels.isNotEmpty()) {
            val arr = JSONArray()
            channels.sortedBy { it.index }.forEach { ch ->
                arr.put(
                    JSONObject().apply {
                        put("index", ch.index)
                        put("name", ch.name)
                        put("secret", ch.secretHex.lowercase())
                    }
                )
            }
            root.put("channels", arr)
        }

        if (BackupItemKind.CONTACTS in included && contacts.isNotEmpty()) {
            val arr = JSONArray()
            contacts.forEach { c ->
                arr.put(
                    JSONObject().apply {
                        put("public_key", c.publicKeyHex.lowercase())
                        put("name", c.name)
                        put("type", c.typeCode)
                        put("flags", c.flags)
                        put("out_path_list", c.outPathHex.lowercase())
                        put("last_advert", c.lastAdvertTimestamp)
                        put("last_modified", c.lastModified)
                        if (c.latitude != null && c.longitude != null) {
                            put("latitude", c.latitude)
                            put("longitude", c.longitude)
                        }
                    }
                )
            }
            root.put("contacts", arr)
        }

        return root.toString(2)
    }

    fun exportMeshcoreOpenEncryptedJson(
        selfInfo: SelfInfo,
        privateKey64: ByteArray?,
        pathHashMode: Int,
        defaultFloodScope: String,
        channels: List<ChannelEntity>,
        contacts: List<ContactEntity>,
        included: Set<BackupItemKind>,
        password: String
    ): String {
        val pubHex = selfInfo.publicKey.toHex().lowercase()
        val devicePrefix = if (pubHex.length >= 12) "_${pubHex.substring(0, 12)}" else ""
        val items = JSONArray()
        val sections = JSONObject()

        val node = JSONObject()
        if (BackupItemKind.IDENTITY_AND_KEY in included) {
            node.put("name", selfInfo.nodeName)
            node.put("publicKey", pubHex)
            items.put("deviceName")
            items.put("publicKey")
            if (privateKey64 != null && privateKey64.size == 64) {
                node.put("privateKey", Base64.encodeToString(privateKey64, Base64.NO_WRAP))
                items.put("privateKey")
            }
        }
        if (BackupItemKind.RADIO_SETTINGS in included) {
            node.put(
                "radio",
                JSONObject().apply {
                    put("frequencyHz", selfInfo.freqHz)
                    put("bandwidthHz", selfInfo.bwHz)
                    put("spreadingFactor", selfInfo.sf)
                    put("codingRate", selfInfo.cr)
                    put("txPowerDbm", selfInfo.txPowerDbm)
                    put("pathHashByteWidth", (pathHashMode + 1).coerceIn(1, 3))
                    put("defaultFloodScope", defaultFloodScope)
                }
            )
            items.put("radioSettings")
        }
        if (node.length() > 0) sections.put("nodeSettings", node)

        if (BackupItemKind.LOCATION in included) {
            sections.put(
                "locationSettings",
                JSONObject().put(
                    "location",
                    JSONObject().apply {
                        put("latitude", selfInfo.latitude)
                        put("longitude", selfInfo.longitude)
                    }
                )
            )
            items.put("location")
        }

        if (BackupItemKind.CHANNELS in included && channels.isNotEmpty()) {
            val chArr = JSONArray()
            channels.sortedBy { it.index }.forEach { ch ->
                val psk = runCatching { ch.secretHex.hexToBytes() }.getOrNull()
                if (psk != null && psk.size == 16) {
                    chArr.put(
                        JSONObject().apply {
                            put("index", ch.index)
                            put("name", ch.name)
                            put("psk", Base64.encodeToString(psk, Base64.NO_WRAP))
                            put("unreadCount", 0)
                        }
                    )
                }
            }
            sections.put(
                "channels",
                JSONObject().put(
                    "preferences",
                    JSONObject().put("channels$devicePrefix", chArr.toString())
                )
            )
            items.put("channels")
        }

        if (BackupItemKind.CONTACTS in included && contacts.isNotEmpty()) {
            val cArr = JSONArray()
            contacts.forEach { c ->
                val pub = runCatching { c.publicKeyHex.hexToBytes() }.getOrNull()
                if (pub != null && pub.size == 32) {
                    val pathBytes = runCatching { c.outPathHex.hexToBytes() }.getOrElse { ByteArray(0) }
                    val pathLen = if (c.outPathLen == 0xFF) -1 else (c.outPathLen and 63)
                    val hashWidth = if (c.outPathLen == 0xFF) 1 else ((c.outPathLen and 0xC0) ushr 6) + 1
                    cArr.put(
                        JSONObject().apply {
                            put("publicKey", Base64.encodeToString(pub, Base64.NO_WRAP))
                            put("name", c.name)
                            put("type", c.typeCode)
                            put("flags", c.flags)
                            put("pathLength", pathLen)
                            put("path", Base64.encodeToString(pathBytes, Base64.NO_WRAP))
                            put("pathHashWidth", hashWidth)
                            if (c.latitude != null) put("latitude", c.latitude)
                            if (c.longitude != null) put("longitude", c.longitude)
                            put("lastSeen", c.lastAdvertTimestamp * 1000L)
                            if (c.lastModified > 0L) put("lastModified", c.lastModified * 1000L)
                            put("lastMessageAt", c.lastAdvertTimestamp * 1000L)
                            put("isActive", true)
                        }
                    )
                }
            }
            sections.put(
                "contacts",
                JSONObject().put(
                    "preferences",
                    JSONObject().put("contacts$devicePrefix", cArr.toString())
                )
            )
            items.put("contacts")
        }

        val payload = JSONObject().apply {
            put("format", FORMAT_PLAIN)
            put("version", BACKUP_VERSION)
            put("sourcePublicKey", pubHex)
            put("items", items)
            put("sections", sections)
        }

        if (password.isEmpty()) return payload.toString(2)

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = derivePbkdf2Key(password, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        val encrypted = cipher.doFinal(payload.toString().toByteArray(Charsets.UTF_8))
        val cipherText = encrypted.copyOfRange(0, encrypted.size - 16)
        val tag = encrypted.copyOfRange(encrypted.size - 16, encrypted.size)

        return JSONObject().apply {
            put("format", FORMAT_ENCRYPTED)
            put("version", BACKUP_VERSION)
            put("kdf", "PBKDF2-HMAC-SHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("cipher", "AES-256-GCM")
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("nonce", Base64.encodeToString(nonce, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(cipherText, Base64.NO_WRAP))
            put("tag", Base64.encodeToString(tag, Base64.NO_WRAP))
        }.toString(2)
    }

    fun parseBackup(contents: String, password: String = ""): ParsedBackup {
        val repaired = contents.replace(
            Regex("""("name"\s*:\s*"(?:\\.|[^"\\])*"\s*)(?=\s*"public_key"\s*:)"""),
            "$1,"
        )
        val obj = JSONObject(repaired)
        val format = obj.optString("format")
        if (format == FORMAT_ENCRYPTED) {
            require(password.isNotEmpty()) { "Wymagane hasło do odszyfrowania kopii" }
            require(
                obj.optInt("version") == BACKUP_VERSION &&
                    obj.optString("kdf") == "PBKDF2-HMAC-SHA256" &&
                    obj.optString("cipher") == "AES-256-GCM"
            ) { "Nieobsługiwany format zaszyfrowanej kopii" }
            val iterations = obj.optInt("iterations")
            require(iterations in 100_000..1_000_000) { "Nieprawidłowe parametry KDF" }
            val salt = Base64.decode(obj.getString("salt"), Base64.DEFAULT)
            val nonce = Base64.decode(obj.getString("nonce"), Base64.DEFAULT)
            val ciphertext = Base64.decode(obj.getString("ciphertext"), Base64.DEFAULT)
            val tag = Base64.decode(obj.getString("tag"), Base64.DEFAULT)
            val key = derivePbkdf2Key(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
            val plainBytes = cipher.doFinal(ciphertext + tag)
            return parseMeshcoreOpenPayload(JSONObject(String(plainBytes, Charsets.UTF_8)))
        }
        if (format == FORMAT_PLAIN) {
            return parseMeshcoreOpenPayload(obj)
        }
        if (obj.has("public_key")) {
            return parseOfficialPayload(obj)
        }
        throw IllegalArgumentException("Nieobsługiwany plik kopii zapasowej")
    }

    private fun parseOfficialPayload(obj: JSONObject): ParsedBackup {
        val pubKey = obj.optString("public_key").lowercase()
        val name = if (obj.has("name")) obj.optString("name").takeIf { it.isNotBlank() } else null
        val privHex = obj.optString("private_key")
        val priv64 = if (privHex.length == 128) runCatching { privHex.hexToBytes() }.getOrNull() else null

        val radio = obj.optJSONObject("radio_settings")
        val rawFreq = radio?.optLong("frequency", -1L)?.takeIf { it > 0L }
        val freqHz = rawFreq?.let { if (it < 10_000_000L) it * 1000L else it }
        val bwHz = radio?.optLong("bandwidth", -1L)?.takeIf { it > 0L }
        val sf = radio?.optInt("spreading_factor", -1)?.takeIf { it in 5..12 }
        val cr = radio?.optInt("coding_rate", -1)?.takeIf { it in 5..8 }
        val tx = radio?.optInt("tx_power", Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }

        val pos = obj.optJSONObject("position_settings")
        val lat = pos?.optDouble("latitude", Double.NaN)?.takeIf { !it.isNaN() }
        val lon = pos?.optDouble("longitude", Double.NaN)?.takeIf { !it.isNaN() }

        val channelsList = mutableListOf<BackupChannel>()
        val chArr = obj.optJSONArray("channels")
        if (chArr != null) {
            for (i in 0 until chArr.length()) {
                val ch = chArr.optJSONObject(i) ?: continue
                val chName = ch.optString("name").takeIf { it.isNotBlank() } ?: continue
                val secHex = ch.optString("secret")
                val sec = if (secHex.length == 32) runCatching { secHex.hexToBytes() }.getOrNull() else null
                if (sec != null && sec.size == 16) {
                    val idx = if (ch.has("index")) ch.optInt("index", i) else i
                    channelsList.add(BackupChannel(idx, chName, sec))
                }
            }
        }

        val contactsList = mutableListOf<BackupContact>()
        val cArr = obj.optJSONArray("contacts")
        if (cArr != null) {
            for (i in 0 until cArr.length()) {
                val c = cArr.optJSONObject(i) ?: continue
                val pkHex = c.optString("public_key")
                val pk = if (pkHex.length == 64) runCatching { pkHex.hexToBytes() }.getOrNull() else null
                if (pk == null || pk.size != 32) continue
                val cName = c.optString("custom_name").ifBlank { c.optString("name", "") }
                val pathHex = c.optString("out_path_list", "")
                val pathBytes = if (pathHex.length >= 2 && pathHex.length % 2 == 0) {
                    runCatching { pathHex.hexToBytes() }.getOrElse { ByteArray(0) }
                } else ByteArray(0)
                val pathLen = if (pathBytes.isEmpty()) 0xFF else pathBytes.size.coerceAtMost(63)
                val cLat = c.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() }
                val cLon = c.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() }
                contactsList.add(
                    BackupContact(
                        publicKey32 = pk,
                        name = cName,
                        typeCode = c.optInt("type", MeshCoreConstants.ADV_TYPE_CHAT),
                        flags = c.optInt("flags", 0),
                        outPathLen = pathLen,
                        outPathBytes = pathBytes,
                        lastAdvertSec = c.optLong("last_advert", 0L),
                        lastModifiedSec = c.optLong("last_modified", 0L),
                        latitude = cLat,
                        longitude = cLon
                    )
                )
            }
        }

        return ParsedBackup(
            isOfficialFormat = true,
            sourcePublicKeyHex = pubKey,
            nodeName = name,
            privateKey64 = priv64,
            freqHz = freqHz,
            bwHz = bwHz,
            sf = sf,
            cr = cr,
            txPowerDbm = tx,
            latitude = lat,
            longitude = lon,
            channels = channelsList,
            contacts = contactsList
        )
    }

    private fun parseMeshcoreOpenPayload(obj: JSONObject): ParsedBackup {
        val sections = obj.optJSONObject("sections") ?: JSONObject()
        val node = sections.optJSONObject("nodeSettings")
        val radio = node?.optJSONObject("radio")
        val locObj = sections.optJSONObject("locationSettings")?.optJSONObject("location")

        val privB64 = node?.optString("privateKey").orEmpty()
        val priv64 = if (privB64.isNotBlank()) runCatching { Base64.decode(privB64, Base64.DEFAULT) }.getOrNull()?.takeIf { it.size == 64 } else null

        val channelsList = mutableListOf<BackupChannel>()
        val chPrefs = sections.optJSONObject("channels")?.optJSONObject("preferences")
        if (chPrefs != null) {
            val keys = chPrefs.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!k.startsWith("channels")) continue
                val arr = runCatching { JSONArray(chPrefs.optString(k)) }.getOrNull() ?: continue
                for (i in 0 until arr.length()) {
                    val ch = arr.optJSONObject(i) ?: continue
                    val name = ch.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val psk = runCatching { Base64.decode(ch.optString("psk"), Base64.DEFAULT) }.getOrNull()
                    if (psk != null && psk.size == 16) {
                        channelsList.add(BackupChannel(ch.optInt("index", i), name, psk))
                    }
                }
            }
        }

        val contactsList = mutableListOf<BackupContact>()
        val cPrefs = sections.optJSONObject("contacts")?.optJSONObject("preferences")
        if (cPrefs != null) {
            val keys = cPrefs.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!k.startsWith("contacts")) continue
                val arr = runCatching { JSONArray(cPrefs.optString(k)) }.getOrNull() ?: continue
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val pk = runCatching { Base64.decode(c.optString("publicKey"), Base64.DEFAULT) }.getOrNull()
                    if (pk == null || pk.size != 32) continue
                    val pathBytes = runCatching { Base64.decode(c.optString("path"), Base64.DEFAULT) }.getOrElse { ByteArray(0) }
                    val rawLen = c.optInt("pathLength", -1)
                    val width = c.optInt("pathHashWidth", 1).coerceIn(1, 3)
                    val encodedPathLen = if (rawLen < 0) 0xFF else (((width - 1) shl 6) or (rawLen and 63))
                    val cLat = c.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() }
                    val cLon = c.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() }
                    contactsList.add(
                        BackupContact(
                            publicKey32 = pk,
                            name = c.optString("name", ""),
                            typeCode = c.optInt("type", MeshCoreConstants.ADV_TYPE_CHAT),
                            flags = c.optInt("flags", 0),
                            outPathLen = encodedPathLen,
                            outPathBytes = pathBytes,
                            lastAdvertSec = c.optLong("lastSeen", 0L) / 1000L,
                            lastModifiedSec = c.optLong("lastModified", 0L) / 1000L,
                            latitude = cLat,
                            longitude = cLon
                        )
                    )
                }
            }
        }

        return ParsedBackup(
            isOfficialFormat = false,
            sourcePublicKeyHex = obj.optString("sourcePublicKey", ""),
            nodeName = node?.optString("name")?.takeIf { it.isNotBlank() },
            privateKey64 = priv64,
            freqHz = radio?.optLong("frequencyHz", -1L)?.takeIf { it > 0L },
            bwHz = radio?.optLong("bandwidthHz", -1L)?.takeIf { it > 0L },
            sf = radio?.optInt("spreadingFactor", -1)?.takeIf { it in 5..12 },
            cr = radio?.optInt("codingRate", -1)?.takeIf { it in 5..8 },
            txPowerDbm = radio?.optInt("txPowerDbm", Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE },
            pathHashWidth = radio?.optInt("pathHashByteWidth", -1)?.takeIf { it in 1..3 },
            defaultFloodScope = radio?.optString("defaultFloodScope")?.takeIf { it.isNotBlank() },
            latitude = locObj?.optDouble("latitude", Double.NaN)?.takeIf { !it.isNaN() },
            longitude = locObj?.optDouble("longitude", Double.NaN)?.takeIf { !it.isNaN() },
            channels = channelsList,
            contacts = contactsList
        )
    }

    private fun derivePbkdf2Key(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
