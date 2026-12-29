package com.cairn.meshcore.protocol

/**
 * Builds binary command frames for the MeshCore Companion Protocol.
 * Verified against `MeshCore/examples/companion_radio/MyMesh.cpp`.
 */
object MeshCoreCommandBuilder {

    fun appStart(appName: String = "CairnAndroid", appVersion: Int = 1): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_APP_START)
        w.writeByte(appVersion)
        w.writeBytes(ByteArray(6)) // reserved
        w.writeString(appName)
        w.writeByte(0)
        return w.toBytes()
    }

    fun deviceQuery(appProtocolVersion: Int = MeshCoreConstants.APP_PROTOCOL_VERSION): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_DEVICE_QUERY.toByte(), appProtocolVersion.toByte())

    fun getContacts(sinceSeconds: Long? = null): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_GET_CONTACTS)
        if (sinceSeconds != null) w.writeUInt32LE(sinceSeconds)
        return w.toBytes()
    }

    fun getContactByKey(publicKey: ByteArray): ByteArray {
        require(publicKey.size >= MeshCoreConstants.PUB_KEY_SIZE) { "Public key must be 32 bytes" }
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_GET_CONTACT_BY_KEY)
        w.writeBytes(publicKey.copyOfRange(0, MeshCoreConstants.PUB_KEY_SIZE))
        return w.toBytes()
    }

    fun getDeviceTime(): ByteArray = byteArrayOf(MeshCoreConstants.CMD_GET_DEVICE_TIME.toByte())

    fun setDeviceTime(epochSeconds: Long): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_DEVICE_TIME)
        w.writeUInt32LE(epochSeconds)
        return w.toBytes()
    }

    fun sendSelfAdvert(flood: Boolean = false): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_SEND_SELF_ADVERT.toByte(), if (flood) 1 else 0)

    fun setAdvertName(name: String): ByteArray {
        val raw = name.toByteArray(Charsets.UTF_8)
        val len = utf8BoundaryLength(raw, MeshCoreConstants.MAX_NAME_SIZE - 1)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_ADVERT_NAME)
        w.writeBytes(raw.copyOfRange(0, len))
        return w.toBytes()
    }

    fun setAdvertLatLon(lat: Double, lon: Double): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_ADVERT_LATLON)
        w.writeInt32LE((lat * 1_000_000.0).toInt())
        w.writeInt32LE((lon * 1_000_000.0).toInt())
        return w.toBytes()
    }

    fun syncNextMessage(): ByteArray = byteArrayOf(MeshCoreConstants.CMD_SYNC_NEXT_MESSAGE.toByte())

    fun sendTextMsg(
        recipientPubKey: ByteArray,
        text: String,
        attempt: Int = 0,
        timestampSeconds: Long = System.currentTimeMillis() / 1000L,
        txtType: Int = MeshCoreConstants.TXT_TYPE_PLAIN
    ): ByteArray {
        require(recipientPubKey.size >= 6) { "Recipient key must be at least 6 bytes" }
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SEND_TXT_MSG)
        w.writeByte(txtType)
        w.writeByte(attempt.coerceIn(0, 255))
        w.writeUInt32LE(timestampSeconds)
        w.writeBytes(recipientPubKey.copyOfRange(0, 6))
        w.writeString(text)
        w.writeByte(0)
        return w.toBytes()
    }

    fun sendChannelTextMsg(
        channelIndex: Int,
        text: String,
        timestampSeconds: Long = System.currentTimeMillis() / 1000L
    ): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SEND_CHANNEL_TXT_MSG)
        w.writeByte(MeshCoreConstants.TXT_TYPE_PLAIN)
        w.writeByte(channelIndex)
        w.writeUInt32LE(timestampSeconds)
        w.writeString(text)
        w.writeByte(0)
        return w.toBytes()
    }

    fun getChannel(channelIndex: Int): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_GET_CHANNEL.toByte(), channelIndex.toByte())

    fun setChannel(channelIndex: Int, name: String, secret16: ByteArray): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_CHANNEL)
        w.writeByte(channelIndex)
        w.writeCString(name, MeshCoreConstants.MAX_NAME_SIZE)
        w.writeBytesPadded(secret16, 16)
        return w.toBytes()
    }

    fun addUpdateContact(
        pubKey: ByteArray,
        type: ContactType,
        flags: Int,
        pathLen: Int,
        path: ByteArray,
        name: String,
        lastAdvertSeconds: Long,
        lat: Double? = null,
        lon: Double? = null,
        lastModifiedSeconds: Long? = null
    ): ByteArray {
        require(pubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_ADD_UPDATE_CONTACT)
        w.writeBytes(pubKey)
        w.writeByte(type.code)
        w.writeByte(flags)
        w.writeByte(pathLen)
        w.writeBytesPadded(path, MeshCoreConstants.MAX_PATH_SIZE)
        w.writeCString(name, MeshCoreConstants.MAX_NAME_SIZE)
        w.writeUInt32LE(lastAdvertSeconds)
        if ((lat != null && lon != null) || lastModifiedSeconds != null) {
            w.writeInt32LE(if (lat != null) (lat * 1_000_000.0).toInt() else 0)
            w.writeInt32LE(if (lon != null) (lon * 1_000_000.0).toInt() else 0)
            if (lastModifiedSeconds != null) {
                w.writeUInt32LE(lastModifiedSeconds)
            }
        }
        return w.toBytes()
    }

    fun removeContact(pubKey: ByteArray): ByteArray {
        require(pubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_REMOVE_CONTACT)
        w.writeBytes(pubKey)
        return w.toBytes()
    }

    fun resetPath(pubKey: ByteArray): ByteArray {
        require(pubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_RESET_PATH)
        w.writeBytes(pubKey)
        return w.toBytes()
    }

    fun shareContact(pubKey: ByteArray): ByteArray {
        require(pubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        return byteArrayOf(MeshCoreConstants.CMD_SHARE_CONTACT.toByte()) + pubKey
    }

    fun exportContact(pubKey: ByteArray? = null): ByteArray {
        return if (pubKey == null) {
            byteArrayOf(MeshCoreConstants.CMD_EXPORT_CONTACT.toByte())
        } else {
            require(pubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
            byteArrayOf(MeshCoreConstants.CMD_EXPORT_CONTACT.toByte()) + pubKey
        }
    }

    fun importContact(contactFrame: ByteArray): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_IMPORT_CONTACT.toByte()) + contactFrame

    fun setRadioParams(
        freqHz: Long,
        bwHz: Long,
        sf: Int,
        cr: Int,
        clientRepeat: Boolean? = null
    ): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_RADIO_PARAMS)
        w.writeUInt32LE(freqHz / 1000L) // MeshCore firmware expects frequency in kHz (150000..2500000)
        w.writeUInt32LE(bwHz)
        w.writeByte(sf)
        w.writeByte(cr)
        if (clientRepeat != null) {
            w.writeByte(if (clientRepeat) 1 else 0)
        }
        return w.toBytes()
    }

    fun setRadioTxPower(powerDbm: Int): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_SET_RADIO_TX_POWER.toByte(), powerDbm.toByte())

    fun setPathHashMode(mode: Int): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_SET_PATH_HASH_MODE.toByte(), 0, mode.coerceIn(0, 2).toByte())

    fun setOtherParams(
        manualAddContacts: Int,
        telemetryFlags: Int,
        advertLocPolicy: Int,
        multiAcks: Int
    ): ByteArray = byteArrayOf(
        MeshCoreConstants.CMD_SET_OTHER_PARAMS.toByte(),
        manualAddContacts.toByte(),
        telemetryFlags.toByte(),
        advertLocPolicy.toByte(),
        multiAcks.toByte()
    )

    fun setAutoAddConfig(flags: Int, maxHops: Int? = null): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_AUTOADD_CONFIG)
        w.writeByte(flags)
        if (maxHops != null) w.writeByte(maxHops.coerceIn(0, 64))
        return w.toBytes()
    }

    fun getAutoAddConfig(): ByteArray = byteArrayOf(MeshCoreConstants.CMD_GET_AUTOADD_CONFIG.toByte())

    fun getBattAndStorage(): ByteArray = byteArrayOf(MeshCoreConstants.CMD_GET_BATT_AND_STORAGE.toByte())

    fun getStats(statsType: Int): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_GET_STATS.toByte(), statsType.toByte())

    fun sendLogin(recipientPubKey: ByteArray, password: String): ByteArray {
        require(recipientPubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SEND_LOGIN)
        w.writeBytes(recipientPubKey)
        w.writeString(password)
        w.writeByte(0)
        return w.toBytes()
    }

    fun logout(recipientPubKey: ByteArray): ByteArray {
        require(recipientPubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        return byteArrayOf(MeshCoreConstants.CMD_LOGOUT.toByte()) + recipientPubKey
    }

    fun sendStatusRequest(recipientPubKey: ByteArray): ByteArray {
        require(recipientPubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        return byteArrayOf(MeshCoreConstants.CMD_SEND_STATUS_REQ.toByte()) + recipientPubKey
    }

    fun sendBinaryRequest(recipientPubKey: ByteArray, payload: ByteArray): ByteArray {
        require(recipientPubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        return byteArrayOf(MeshCoreConstants.CMD_SEND_BINARY_REQ.toByte()) + recipientPubKey + payload
    }

    fun sendPathDiscoveryRequest(recipientPubKey: ByteArray): ByteArray {
        require(recipientPubKey.size == MeshCoreConstants.PUB_KEY_SIZE)
        return byteArrayOf(MeshCoreConstants.CMD_SEND_PATH_DISCOVERY_REQ.toByte(), 0) + recipientPubKey
    }

    fun sendTracePath(tag: Long, authCode: Long, flags: Int, path: ByteArray = byteArrayOf()): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SEND_TRACE_PATH)
        w.writeUInt32LE(tag)
        w.writeUInt32LE(authCode)
        w.writeByte(flags)
        if (path.isNotEmpty()) w.writeBytes(path)
        return w.toBytes()
    }

    fun sendControlDiscoverReq(
        tag: Long,
        prefixOnly: Boolean = false,
        typeMask: Int = (1 shl MeshCoreConstants.ADV_TYPE_REPEATER) or
            (1 shl MeshCoreConstants.ADV_TYPE_ROOM) or
            (1 shl MeshCoreConstants.ADV_TYPE_SENSOR)
    ): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SEND_CONTROL_DATA)
        w.writeByte((MeshCoreConstants.CONTROL_SUBTYPE_DISCOVER_REQ shl 4) or (if (prefixOnly) 0x01 else 0x00))
        w.writeByte(typeMask)
        w.writeUInt32LE(tag)
        w.writeUInt32LE(0L)
        return w.toBytes()
    }

    fun setDevicePin(pin: Long): ByteArray {
        require(pin == 0L || pin in 100_000L..999_999L) { "PIN must be 0 or 6 digits" }
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_DEVICE_PIN)
        w.writeUInt32LE(pin)
        return w.toBytes()
    }

    fun setFloodScope(region: String): ByteArray {
        if (region.isEmpty()) {
            return byteArrayOf(MeshCoreConstants.CMD_SET_FLOOD_SCOPE_KEY.toByte(), 0)
        }
        val key = MeshCoreProtocolHelper.hashtagChannelKey(region)
        return byteArrayOf(MeshCoreConstants.CMD_SET_FLOOD_SCOPE_KEY.toByte(), 0) + key
    }

    fun setFloodScopeUnscoped(): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_SET_FLOOD_SCOPE_KEY.toByte(), 1)

    fun setDefaultFloodScope(region: String): ByteArray {
        val clean = region.removePrefix("#")
        if (clean.isEmpty()) return byteArrayOf(MeshCoreConstants.CMD_SET_DEFAULT_FLOOD_SCOPE.toByte())
        val nameBytes = clean.toByteArray(Charsets.UTF_8)
        require(nameBytes.size < MeshCoreConstants.DEFAULT_FLOOD_SCOPE_NAME_SIZE)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.CMD_SET_DEFAULT_FLOOD_SCOPE)
        w.writeCString(clean, MeshCoreConstants.DEFAULT_FLOOD_SCOPE_NAME_SIZE)
        w.writeBytes(MeshCoreProtocolHelper.hashtagChannelKey(clean))
        return w.toBytes()
    }

    fun getDefaultFloodScope(): ByteArray = byteArrayOf(MeshCoreConstants.CMD_GET_DEFAULT_FLOOD_SCOPE.toByte())

    fun runCliCommand(command: String): ByteArray {
        val bytes = command.toByteArray(Charsets.UTF_8)
        require(bytes.size >= 2 && bytes.size <= MeshCoreConstants.MAX_TX_FRAME_SIZE - 1)
        return byteArrayOf(MeshCoreConstants.CMD_RUN_CLI_COMMAND.toByte()) + bytes
    }

    fun reboot(): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_REBOOT.toByte()) + "reboot".toByteArray(Charsets.US_ASCII)

    fun exportPrivateKey(): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_EXPORT_PRIVATE_KEY.toByte())

    fun importPrivateKey(key64: ByteArray): ByteArray {
        require(key64.size == 64) { "Private key must be 64 bytes" }
        return byteArrayOf(MeshCoreConstants.CMD_IMPORT_PRIVATE_KEY.toByte()) + key64
    }

    fun factoryReset(): ByteArray =
        byteArrayOf(MeshCoreConstants.CMD_FACTORY_RESET.toByte()) + "reset".toByteArray(Charsets.US_ASCII)
}
