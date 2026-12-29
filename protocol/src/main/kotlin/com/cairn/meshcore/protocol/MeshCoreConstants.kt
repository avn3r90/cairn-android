package com.cairn.meshcore.protocol

/**
 * MeshCore Companion Protocol constants verified against
 * MeshCore firmware (`examples/companion_radio/MyMesh.cpp`)
 * and `meshcore-open` (`lib/connector/meshcore_protocol.dart`, MIT).
 */
object MeshCoreConstants {
    // BLE Nordic UART Service (NUS)
    const val BLE_SERVICE_UUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
    const val BLE_RX_CHAR_UUID = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
    const val BLE_TX_CHAR_UUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"
    const val BLE_CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    const val DEFAULT_TCP_PORT = 5000
    const val DEFAULT_BAUD_RATE = 115200

    // Frame limits
    const val PUB_KEY_SIZE = 32
    const val SIGNATURE_SIZE = 64
    const val MAX_PATH_SIZE = 64
    const val MAX_NAME_SIZE = 32
    const val MAX_TX_FRAME_SIZE = 172
    const val MAX_RX_FRAME_SIZE = 176
    const val MAX_TEXT_PAYLOAD_BYTES = 160
    const val MAX_TEXT_AFTER_ATTEMPT_3 = MAX_TEXT_PAYLOAD_BYTES - 2
    const val MAX_PATH_HASH_WIDTH = 3
    const val APP_PROTOCOL_VERSION = 4
    const val DEFAULT_FLOOD_SCOPE_NAME_SIZE = 31
    const val FLOOD_SCOPE_KEY_SIZE = 16
    const val MAX_CHANNEL_DATA_PAYLOAD = 165

    // Well-known #Public channel 16-byte secret (base64: izOH6cXN6mrJ5e26oRXNcg==)
    val PUBLIC_CHANNEL_PSK: ByteArray = byteArrayOf(
        0x8b.toByte(), 0x33, 0x87.toByte(), 0xe9.toByte(),
        0xc5.toByte(), 0xcd.toByte(), 0xea.toByte(), 0x6a,
        0xc9.toByte(), 0xe5.toByte(), 0xed.toByte(), 0xba.toByte(),
        0xa1.toByte(), 0x15, 0xcd.toByte(), 0x72
    )

    // Commands (App -> Radio)
    const val CMD_APP_START = 1
    const val CMD_SEND_TXT_MSG = 2
    const val CMD_SEND_CHANNEL_TXT_MSG = 3
    const val CMD_GET_CONTACTS = 4
    const val CMD_GET_DEVICE_TIME = 5
    const val CMD_SET_DEVICE_TIME = 6
    const val CMD_SEND_SELF_ADVERT = 7
    const val CMD_SET_ADVERT_NAME = 8
    const val CMD_ADD_UPDATE_CONTACT = 9
    const val CMD_SYNC_NEXT_MESSAGE = 10
    const val CMD_SET_RADIO_PARAMS = 11
    const val CMD_SET_RADIO_TX_POWER = 12
    const val CMD_RESET_PATH = 13
    const val CMD_SET_ADVERT_LATLON = 14
    const val CMD_REMOVE_CONTACT = 15
    const val CMD_SHARE_CONTACT = 16
    const val CMD_EXPORT_CONTACT = 17
    const val CMD_IMPORT_CONTACT = 18
    const val CMD_REBOOT = 19
    const val CMD_GET_BATT_AND_STORAGE = 20
    const val CMD_SET_TUNING_PARAMS = 21
    const val CMD_DEVICE_QUERY = 22
    const val CMD_EXPORT_PRIVATE_KEY = 23
    const val CMD_IMPORT_PRIVATE_KEY = 24
    const val CMD_SEND_RAW_DATA = 25
    const val CMD_SEND_LOGIN = 26
    const val CMD_SEND_STATUS_REQ = 27
    const val CMD_HAS_CONNECTION = 28
    const val CMD_LOGOUT = 29
    const val CMD_GET_CONTACT_BY_KEY = 30
    const val CMD_GET_CHANNEL = 31
    const val CMD_SET_CHANNEL = 32
    const val CMD_SIGN_START = 33
    const val CMD_SIGN_DATA = 34
    const val CMD_SIGN_FINISH = 35
    const val CMD_SEND_TRACE_PATH = 36
    const val CMD_SET_DEVICE_PIN = 37
    const val CMD_SET_OTHER_PARAMS = 38
    const val CMD_SEND_TELEMETRY_REQ = 39
    const val CMD_GET_CUSTOM_VARS = 40
    const val CMD_SET_CUSTOM_VAR = 41
    const val CMD_GET_ADVERT_PATH = 42
    const val CMD_GET_TUNING_PARAMS = 43
    const val CMD_SEND_BINARY_REQ = 50
    const val CMD_FACTORY_RESET = 51
    const val CMD_SEND_PATH_DISCOVERY_REQ = 52
    const val CMD_SET_FLOOD_SCOPE_KEY = 54
    const val CMD_SEND_CONTROL_DATA = 55
    const val CMD_GET_STATS = 56
    const val CMD_SEND_ANON_REQ = 57
    const val CMD_SET_AUTOADD_CONFIG = 58
    const val CMD_GET_AUTOADD_CONFIG = 59
    const val CMD_GET_ALLOWED_REPEAT_FREQ = 60
    const val CMD_SET_PATH_HASH_MODE = 61
    const val CMD_SEND_CHANNEL_DATA = 62
    const val CMD_SET_DEFAULT_FLOOD_SCOPE = 63
    const val CMD_GET_DEFAULT_FLOOD_SCOPE = 64
    const val CMD_SEND_RAW_PACKET = 65
    const val CMD_RUN_CLI_COMMAND = 66

    // Stats sub-types
    const val STATS_TYPE_CORE = 0
    const val STATS_TYPE_RADIO = 1
    const val STATS_TYPE_PACKETS = 2

    // Responses (Radio -> App)
    const val RESP_CODE_OK = 0
    const val RESP_CODE_ERR = 1
    const val RESP_CODE_CONTACTS_START = 2
    const val RESP_CODE_CONTACT = 3
    const val RESP_CODE_END_OF_CONTACTS = 4
    const val RESP_CODE_SELF_INFO = 5
    const val RESP_CODE_SENT = 6
    const val RESP_CODE_CONTACT_MSG_RECV = 7
    const val RESP_CODE_CHANNEL_MSG_RECV = 8
    const val RESP_CODE_CURR_TIME = 9
    const val RESP_CODE_NO_MORE_MESSAGES = 10
    const val RESP_CODE_EXPORT_CONTACT = 11
    const val RESP_CODE_BATT_AND_STORAGE = 12
    const val RESP_CODE_DEVICE_INFO = 13
    const val RESP_CODE_PRIVATE_KEY = 14
    const val RESP_CODE_DISABLED = 15
    const val RESP_CODE_CONTACT_MSG_RECV_V3 = 16
    const val RESP_CODE_CHANNEL_MSG_RECV_V3 = 17
    const val RESP_CODE_CHANNEL_INFO = 18
    const val RESP_CODE_SIGN_START = 19
    const val RESP_CODE_SIGNATURE = 20
    const val RESP_CODE_CUSTOM_VARS = 21
    const val RESP_CODE_ADVERT_PATH = 22
    const val RESP_CODE_TUNING_PARAMS = 23
    const val RESP_CODE_STATS = 24
    const val RESP_CODE_AUTOADD_CONFIG = 25
    const val RESP_ALLOWED_REPEAT_FREQ = 26
    const val RESP_CODE_CHANNEL_DATA_RECV = 27
    const val RESP_CODE_DEFAULT_FLOOD_SCOPE = 28
    const val RESP_CODE_CLI_REPLY = 29

    // Async push codes (Radio -> App)
    const val PUSH_CODE_ADVERT = 0x80
    const val PUSH_CODE_PATH_UPDATED = 0x81
    const val PUSH_CODE_SEND_CONFIRMED = 0x82
    const val PUSH_CODE_MSG_WAITING = 0x83
    const val PUSH_CODE_RAW_DATA = 0x84
    const val PUSH_CODE_LOGIN_SUCCESS = 0x85
    const val PUSH_CODE_LOGIN_FAIL = 0x86
    const val PUSH_CODE_STATUS_RESPONSE = 0x87
    const val PUSH_CODE_LOG_RX_DATA = 0x88
    const val PUSH_CODE_TRACE_DATA = 0x89
    const val PUSH_CODE_NEW_ADVERT = 0x8A
    const val PUSH_CODE_TELEMETRY_RESPONSE = 0x8B
    const val PUSH_CODE_BINARY_RESPONSE = 0x8C
    const val PUSH_CODE_PATH_DISCOVERY_RESPONSE = 0x8D
    const val PUSH_CODE_CONTROL_DATA = 0x8E
    const val PUSH_CODE_CONTACT_DELETED = 0x8F
    const val PUSH_CODE_CONTACTS_FULL = 0x90

    // Error codes
    const val ERR_CODE_UNSUPPORTED_CMD = 1
    const val ERR_CODE_NOT_FOUND = 2
    const val ERR_CODE_TABLE_FULL = 3
    const val ERR_CODE_BAD_STATE = 4
    const val ERR_CODE_FILE_IO_ERROR = 5
    const val ERR_CODE_ILLEGAL_ARG = 6

    // Advert / Contact types
    const val ADV_TYPE_NONE = 0
    const val ADV_TYPE_CHAT = 1
    const val ADV_TYPE_REPEATER = 2
    const val ADV_TYPE_ROOM = 3
    const val ADV_TYPE_SENSOR = 4

    // Contact flags
    const val CONTACT_FLAG_FAVORITE = 0x01
    const val CONTACT_FLAG_TELE_BASE = 0x02
    const val CONTACT_FLAG_TELE_LOC = 0x04
    const val CONTACT_FLAG_TELE_ENV = 0x08

    // Text message types
    const val TXT_TYPE_PLAIN = 0
    const val TXT_TYPE_CLI_DATA = 1
    const val TXT_TYPE_SIGNED_PLAIN = 2
    const val TXT_TYPE_CLI_COMMAND = 3

    // Binary / Repeater request types
    const val REQ_TYPE_GET_STATUS = 0x01
    const val REQ_TYPE_KEEP_ALIVE = 0x02
    const val REQ_TYPE_GET_TELEMETRY = 0x03
    const val REQ_TYPE_GET_MMA = 0x04
    const val REQ_TYPE_GET_ACCESS_LIST = 0x05
    const val REQ_TYPE_GET_NEIGHBORS = 0x06
    const val REQ_TYPE_GET_OWNER_INFO = 0x07
    const val REQ_TYPE_TELEM_SUBSCRIBE = 0x08
    const val REQ_TYPE_TELEM_UNSUBSCRIBE = 0x09

    const val RESP_SERVER_LOGIN_OK = 0

    // Control sub-types
    const val CONTROL_SUBTYPE_DISCOVER_REQ = 0x08
    const val CONTROL_SUBTYPE_DISCOVER_RESP = 0x09

    // Payload types (on-air MeshCore packet header)
    const val PAYLOAD_TYPE_REQ = 0x00
    const val PAYLOAD_TYPE_RESPONSE = 0x01
    const val PAYLOAD_TYPE_TXT_MSG = 0x02
    const val PAYLOAD_TYPE_ACK = 0x03
    const val PAYLOAD_TYPE_ADVERT = 0x04
    const val PAYLOAD_TYPE_GRP_TXT = 0x05
    const val PAYLOAD_TYPE_GRP_DATA = 0x06
    const val PAYLOAD_TYPE_ANON_REQ = 0x07
    const val PAYLOAD_TYPE_PATH = 0x08
    const val PAYLOAD_TYPE_TRACE = 0x09
    const val PAYLOAD_TYPE_MULTIPART = 0x0A
    const val PAYLOAD_TYPE_CONTROL = 0x0B
    const val PAYLOAD_TYPE_RAW_CUSTOM = 0x0F

    // Auto-add config flags
    const val AUTO_ADD_OVERWRITE_OLDEST = 1 shl 0
    const val AUTO_ADD_CHAT = 1 shl 1
    const val AUTO_ADD_REPEATER = 1 shl 2
    const val AUTO_ADD_ROOM_SERVER = 1 shl 3
    const val AUTO_ADD_SENSOR = 1 shl 4
}
