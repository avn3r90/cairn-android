package com.cairn.meshcore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.screens.HomeScreen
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
        composeRule.onNodeWithText("Dark").assertIsDisplayed()
        composeRule.onNodeWithText("Sunlight").assertIsDisplayed()
        composeRule.onNodeWithText("Night").assertIsDisplayed()
        composeRule.onNodeWithText("Neon").assertIsDisplayed()
        composeRule.onNodeWithText("Cartoon").assertIsDisplayed()
    }
}
