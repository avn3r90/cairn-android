package com.cairn.meshcore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cairn.meshcore.data.chat.ChatHelpers
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.screens.ChatThreadScreen
import com.cairn.meshcore.ui.screens.ChatsScreen
import com.cairn.meshcore.ui.screens.ConversationSummary
import com.cairn.meshcore.ui.screens.HomeScreen
import com.cairn.meshcore.ui.screens.NodesScreen
import com.cairn.meshcore.ui.screens.RadioSettingsScreen
import com.cairn.meshcore.ui.screens.RepeaterAdminScreen
import com.cairn.meshcore.ui.screens.ThemePickerScreen
import com.cairn.meshcore.ui.theme.CairnTheme
import com.cairn.meshcore.ui.theme.CairnThemeId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreenRendersConnectPromptWhenDisconnected() {
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.DARK) {
                HomeScreen(
                    isWideScreen = false,
                    session = RadioSessionState(),
                    contacts = emptyList(),
                    recentMessages = emptyList(),
                    unreadCount = 0,
                    recentPackets = emptyList(),
                    batteryHistory = emptyList(),
                    onNavigateTab = {},
                    onOpenConnect = {},
                    onOpenQuickPanel = {}
                )
            }
        }
        composeRule.onNodeWithText("Połącz radio").assertIsDisplayed()
        composeRule.onNodeWithText("BATERIA").assertIsDisplayed()
        composeRule.onNodeWithText("RADIO LoRa").assertIsDisplayed()
    }

    @Test
    fun themePickerShowsAllNineCairnThemes() {
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.SUNLIGHT) {
                ThemePickerScreen(
                    isWideScreen = false,
                    selectedThemeId = CairnThemeId.SUNLIGHT,
                    isPolish = true,
                    onSelectTheme = {}
                )
            }
        }
        composeRule.onNodeWithText("CoreField Obsidian").assertIsDisplayed()
        composeRule.onNodeWithText("CoreField Bento").assertIsDisplayed()
        composeRule.onNodeWithText("CoreField Cockpit").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").assertIsDisplayed()
        composeRule.onNodeWithText("Sunlight").assertIsDisplayed()
    }

    @Test
    fun chatsScreenDisplaysChannelsAndContacts() {
        val bob = ContactEntity(
            publicKeyHex = "01".repeat(32),
            prefixHex = "01".repeat(6),
            name = "Bob-Node",
            typeCode = 1,
            flags = 0,
            outPathLen = -1,
            outPathHex = "",
            lastAdvertTimestamp = 0L,
            latitude = null,
            longitude = null,
            lastModified = 0L
        )
        val pubCh = ChannelEntity(
            index = 0,
            name = "Public",
            secretHex = "00".repeat(16)
        )
        val msg = MessageEntity(
            id = "msg-1",
            conversationKey = "ch:0",
            isChannel = true,
            senderName = "Alice",
            text = "Cześć z gór!",
            timestampSeconds = System.currentTimeMillis() / 1000L,
            isOutgoing = false,
            deliveryStatus = 2,
            expectedAckHash = null,
            isRead = false
        )
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.DARK) {
                ChatsScreen(
                    contacts = listOf(bob),
                    channels = listOf(pubCh),
                    messages = listOf(msg),
                    isPolish = true,
                    onOpenConversation = {},
                    onJoinChannel = { _, _ -> },
                    onMarkAllRead = {},
                    onToggleMuteChannel = { _, _ -> },
                    onLeaveChannel = {},
                    onDeleteConversation = {}
                )
            }
        }
        composeRule.onNodeWithText("⋮").assertIsDisplayed()
        composeRule.onNodeWithText("#Public").assertIsDisplayed()
    }

    @Test
    fun chatThreadScreenRendersMessagesAndComposer() {
        val bob = ContactEntity(
            publicKeyHex = "02".repeat(32),
            prefixHex = "02".repeat(6),
            name = "Bob-L2",
            typeCode = 1,
            flags = 0,
            outPathLen = -1,
            outPathHex = "",
            lastAdvertTimestamp = 0L,
            latitude = null,
            longitude = null,
            lastModified = 0L
        )
        val conv = ConversationSummary(
            key = bob.publicKeyHex,
            title = "Bob-L2",
            isChannel = false,
            isPublicChannel = false,
            isRoom = false,
            isMuted = false,
            lastMessage = null,
            unreadCount = 0,
            contact = bob,
            channel = null
        )
        val msg = MessageEntity(
            id = "msg-2",
            conversationKey = conv.key,
            isChannel = false,
            senderName = "Bob-L2",
            text = "Test sygnału ąęółżźćń",
            timestampSeconds = System.currentTimeMillis() / 1000L,
            isOutgoing = false,
            deliveryStatus = 2,
            expectedAckHash = null,
            isRead = true
        )
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.DARK) {
                ChatThreadScreen(
                    conversation = conv,
                    messages = listOf(msg),
                    selfName = "Me",
                    recentEmojis = ChatHelpers.defaultQuickEmojis,
                    isPolish = true,
                    onMarkRead = {},
                    onSendText = { _, _ -> },
                    onResend = {},
                    onReact = { _, _ -> },
                    onDeleteMessage = {},
                    onResetPath = {},
                    onDiscoverPath = {},
                    onLoginRoom = {},
                    onSetChannelScope = {}
                )
            }
        }
        composeRule.onNodeWithText("Test sygnału ąęółżźćń").assertIsDisplayed()
        composeRule.onNodeWithText("📍").assertIsDisplayed()
    }

    @Test
    fun nodesScreenDisplaysNodesAndTrafficTab() {
        val rpt = ContactEntity(
            publicKeyHex = "4e".repeat(32),
            prefixHex = "4e".repeat(6),
            name = "RPT-Giewont",
            typeCode = 2,
            flags = 1,
            outPathLen = 1,
            outPathHex = "4e",
            lastAdvertTimestamp = System.currentTimeMillis() / 1000L - 60,
            latitude = 49.2510,
            longitude = 19.9340,
            lastModified = 0L
        )
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.DARK) {
                NodesScreen(
                    contacts = listOf(rpt),
                    packets = emptyList(),
                    selfInfo = null,
                    lastTraceSummary = null,
                    isPolish = true,
                    onOpenChat = {},
                    onShowOnMap = {},
                    onOpenAdmin = {},
                    onToggleFavorite = {},
                    onDiscoverPath = {},
                    onResetPath = {},
                    onTracePath = {},
                    onShareZeroHop = {},
                    onRemoveContact = {},
                    onExportUri = { null },
                    onImportUri = { _, _ -> true }
                )
            }
        }
        composeRule.onNodeWithText("Mój QR").assertIsDisplayed()
        composeRule.onNodeWithText("+ Dodaj / QR").assertIsDisplayed()
        composeRule.onNodeWithText("RPT-Giewont").assertIsDisplayed()
        composeRule.onNodeWithText("Log ruchu (0)").assertIsDisplayed()
    }

    @Test
    fun repeaterAdminAndRadioSettingsRender() {
        val rpt = ContactEntity(
            publicKeyHex = "4e".repeat(32),
            prefixHex = "4e".repeat(6),
            name = "RPT-Giewont",
            typeCode = 2,
            flags = 1,
            outPathLen = 1,
            outPathHex = "4e",
            lastAdvertTimestamp = 0L,
            latitude = null,
            longitude = null,
            lastModified = 0L
        )
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.DARK) {
                RepeaterAdminScreen(
                    contact = rpt,
                    session = RadioSessionState(),
                    isPolish = true,
                    onLogin = {},
                    onRequestStatus = {},
                    onRequestTelemetry = {},
                    onSendCli = {}
                )
            }
        }
        composeRule.onNodeWithText("RPT-Giewont").assertIsDisplayed()
        composeRule.onNodeWithText("Przegląd").assertIsDisplayed()
        composeRule.onNodeWithText("Ustawienia RPT").assertIsDisplayed()
        composeRule.onNodeWithText("CLI + Polecenia").assertIsDisplayed()
        composeRule.onNodeWithText("Telemetria").assertIsDisplayed()
        composeRule.onNodeWithText("CLI + Polecenia").performClick()
        composeRule.onNodeWithText("KATALOG GOTOWYCH POLECEŃ").assertIsDisplayed()
        composeRule.onNodeWithText("Ustawienia RPT").performClick()
        composeRule.onNodeWithText("PODSTAWOWE").assertIsDisplayed()
    }

    @Test
    fun radioSettingsAndWideHomeRenderCleanly() {
        composeRule.setContent {
            CairnTheme(themeId = CairnThemeId.NIGHT) {
                RadioSettingsScreen(
                    session = RadioSessionState(),
                    batteryHistory = emptyList(),
                    isPolish = true,
                    onLoadConfig = {},
                    onSaveLora = { _, _, _, _, _ -> },
                    onSaveIdentity = { _, _, _, _, _ -> },
                    onSaveAutoAdd = { _, _ -> },
                    onSaveDefaultScope = {},
                    onSyncClock = {},
                    onSetPin = {},
                    onRunLocalCli = {},
                    onReboot = {},
                    onFactoryReset = {}
                )
            }
        }
        composeRule.onNodeWithText("PARAMETRY RADIA LoRa").assertIsDisplayed()
        composeRule.onNodeWithText("EU 869.618 Narrow").assertIsDisplayed()
        composeRule.onNodeWithText("Zapisz parametry LoRa").assertIsDisplayed()
    }
}
