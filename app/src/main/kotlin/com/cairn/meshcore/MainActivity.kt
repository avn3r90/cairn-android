package com.cairn.meshcore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cairn.meshcore.data.local.AppPreferences
import com.cairn.meshcore.data.transport.BleRadioTransport
import com.cairn.meshcore.data.transport.TcpRadioTransport
import com.cairn.meshcore.data.transport.UsbSerialRadioTransport
import com.cairn.meshcore.protocol.DemoRadioTransport
import com.cairn.meshcore.service.MeshForegroundService
import com.cairn.meshcore.ui.components.CairnBottomBar
import com.cairn.meshcore.ui.components.CairnNavigationRail
import com.cairn.meshcore.ui.components.CairnStatusBar
import com.cairn.meshcore.ui.components.CairnTab
import com.cairn.meshcore.ui.components.QuickPanelSheet
import com.cairn.meshcore.ui.components.tabColorFor
import com.cairn.meshcore.ui.components.tabLabelFor
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.i18n.stringsForTag
import com.cairn.meshcore.ui.screens.ChatsPreviewScreen
import com.cairn.meshcore.ui.screens.ConnectScreen
import com.cairn.meshcore.ui.screens.HomeScreen
import com.cairn.meshcore.ui.screens.MapPlaceholderScreen
import com.cairn.meshcore.ui.screens.NodesPreviewScreen
import com.cairn.meshcore.ui.screens.SettingsScreen
import com.cairn.meshcore.ui.screens.ThemePickerScreen
import com.cairn.meshcore.ui.theme.CairnTheme
import com.cairn.meshcore.ui.theme.CairnThemeId
import com.cairn.meshcore.ui.theme.LocalCairnColors
import kotlinx.coroutines.launch

enum class SubRoute {
    NONE, CONNECT, THEMES
}

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CairnApp

        setContent {
            val windowSize = calculateWindowSizeClass(this)
            val isWide = windowSize.widthSizeClass != WindowWidthSizeClass.Compact

            val prefs by app.settingsDataStore.preferences.collectAsStateWithLifecycle(AppPreferences())
            val session by app.sessionManager.state.collectAsStateWithLifecycle()
            val contacts by app.database.contactDao().observeAll().collectAsStateWithLifecycle(emptyList())
            val channels by app.database.channelDao().observeAll().collectAsStateWithLifecycle(emptyList())
            val messages by app.database.messageDao().observeRecent().collectAsStateWithLifecycle(emptyList())
            val unreadCount by app.database.messageDao().observeUnreadCount().collectAsStateWithLifecycle(0)
            val packets by app.database.packetLogDao().observeRecent().collectAsStateWithLifecycle(emptyList())
            val batteryHistory by app.database.batteryDao().observeRecent().collectAsStateWithLifecycle(emptyList())

            val themeId = CairnThemeId.fromId(prefs.themeId)
            val strings = stringsForTag(prefs.languageTag)

            LaunchedEffect(prefs.backgroundServiceEnabled, session.isConnected) {
                if (prefs.backgroundServiceEnabled && session.isConnected) {
                    MeshForegroundService.start(this@MainActivity)
                } else if (!prefs.backgroundServiceEnabled) {
                    MeshForegroundService.stop(this@MainActivity)
                }
            }

            CairnTheme(themeId = themeId) {
                CompositionLocalProvider(LocalCairnStrings provides strings) {
                    CairnRootContent(
                        isWide = isWide,
                        app = app,
                        prefs = prefs,
                        session = session,
                        contacts = contacts,
                        channels = channels,
                        messages = messages,
                        unreadCount = unreadCount,
                        packets = packets,
                        batteryHistory = batteryHistory
                    )
                }
            }
        }
    }
}

@Composable
private fun CairnRootContent(
    isWide: Boolean,
    app: CairnApp,
    prefs: AppPreferences,
    session: com.cairn.meshcore.data.session.RadioSessionState,
    contacts: List<com.cairn.meshcore.data.local.ContactEntity>,
    channels: List<com.cairn.meshcore.data.local.ChannelEntity>,
    messages: List<com.cairn.meshcore.data.local.MessageEntity>,
    unreadCount: Int,
    packets: List<com.cairn.meshcore.data.local.PacketLogEntity>,
    batteryHistory: List<com.cairn.meshcore.data.local.BatterySampleEntity>
) {
    val scope = rememberCoroutineScope()
    val c = LocalCairnColors.current
    val s = LocalCairnStrings.current

    var selectedTab by remember { mutableStateOf(CairnTab.HOME) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var showQuickPanel by remember { mutableStateOf(false) }

    BackHandler(enabled = subRoute != SubRoute.NONE || selectedTab != CairnTab.HOME) {
        if (subRoute != SubRoute.NONE) {
            subRoute = SubRoute.NONE
        } else {
            selectedTab = CairnTab.HOME
        }
    }

    val title = when (subRoute) {
        SubRoute.CONNECT -> s.settingsConnect
        SubRoute.THEMES -> s.themeTitle
        SubRoute.NONE -> if (selectedTab == CairnTab.HOME) {
            session.selfInfo?.nodeName ?: "CAIRN"
        } else {
            tabLabelFor(selectedTab)
        }
    }
    val tabColor = tabColorFor(selectedTab)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        CairnStatusBar(
            title = title,
            tabColor = tabColor,
            session = session,
            rfPulseFlow = app.sessionManager.rfPulse,
            canNavigateBack = subRoute != SubRoute.NONE,
            onBackClick = { subRoute = SubRoute.NONE },
            onBarClick = { showQuickPanel = true }
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            if (isWide) {
                CairnNavigationRail(
                    selectedTab = selectedTab,
                    unreadCount = unreadCount,
                    newAdvertsCount = session.newAdvertCount,
                    onSelect = { tab ->
                        subRoute = SubRoute.NONE
                        selectedTab = tab
                        if (tab == CairnTab.NODES) app.sessionManager.clearNewAdverts()
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when (subRoute) {
                    SubRoute.CONNECT -> ConnectScreen(
                        session = session,
                        initialTcpHost = prefs.lastTcpHost,
                        initialTcpPort = prefs.lastTcpPort,
                        onConnectDemo = {
                            scope.launch {
                                app.sessionManager.connectWith { DemoRadioTransport() }
                                subRoute = SubRoute.NONE
                            }
                        },
                        onConnectBle = { dev ->
                            scope.launch {
                                app.settingsDataStore.saveLastBle(dev.address, dev.name)
                                app.sessionManager.connectWith {
                                    BleRadioTransport(app, dev.address, dev.name)
                                }
                                subRoute = SubRoute.NONE
                            }
                        },
                        onConnectUsb = { usb ->
                            scope.launch {
                                app.sessionManager.connectWith {
                                    UsbSerialRadioTransport(app, usb.deviceId)
                                }
                                subRoute = SubRoute.NONE
                            }
                        },
                        onConnectTcp = { host, port ->
                            scope.launch {
                                app.settingsDataStore.saveLastTcp(host, port)
                                app.sessionManager.connectWith { TcpRadioTransport(host, port) }
                                subRoute = SubRoute.NONE
                            }
                        },
                        onDisconnect = {
                            scope.launch { app.sessionManager.disconnect() }
                        }
                    )

                    SubRoute.THEMES -> ThemePickerScreen(
                        isWideScreen = isWide,
                        selectedThemeId = CairnThemeId.fromId(prefs.themeId),
                        isPolish = prefs.languageTag.startsWith("pl"),
                        onSelectTheme = { id ->
                            scope.launch { app.settingsDataStore.setThemeId(id.id) }
                        }
                    )

                    SubRoute.NONE -> when (selectedTab) {
                        CairnTab.HOME -> HomeScreen(
                            isWideScreen = isWide,
                            session = session,
                            contacts = contacts,
                            recentMessages = messages,
                            unreadCount = unreadCount,
                            recentPackets = packets,
                            batteryHistory = batteryHistory,
                            onNavigateTab = { tab ->
                                selectedTab = tab
                                if (tab == CairnTab.NODES) app.sessionManager.clearNewAdverts()
                            },
                            onOpenConnect = { subRoute = SubRoute.CONNECT },
                            onOpenQuickPanel = { showQuickPanel = true }
                        )
                        CairnTab.CHATS -> ChatsPreviewScreen(channels = channels, messages = messages)
                        CairnTab.NODES -> NodesPreviewScreen(contacts = contacts, packets = packets)
                        CairnTab.MAP -> MapPlaceholderScreen(contacts = contacts)
                        CairnTab.SETTINGS -> SettingsScreen(
                            isWideScreen = isWide,
                            session = session,
                            prefs = prefs,
                            onOpenConnect = { subRoute = SubRoute.CONNECT },
                            onOpenThemes = { subRoute = SubRoute.THEMES },
                            onToggleLanguage = { tag ->
                                scope.launch { app.settingsDataStore.setLanguageTag(tag) }
                            },
                            onToggleAutoReconnect = { en ->
                                scope.launch { app.settingsDataStore.setAutoReconnect(en) }
                            },
                            onToggleBackgroundService = { en ->
                                scope.launch { app.settingsDataStore.setBackgroundService(en) }
                            }
                        )
                    }
                }
            }
        }

        if (!isWide) {
            CairnBottomBar(
                selectedTab = selectedTab,
                unreadCount = unreadCount,
                newAdvertsCount = session.newAdvertCount,
                onSelect = { tab ->
                    subRoute = SubRoute.NONE
                    selectedTab = tab
                    if (tab == CairnTab.NODES) app.sessionManager.clearNewAdverts()
                }
            )
        }
    }

    if (showQuickPanel) {
        QuickPanelSheet(
            session = session,
            onDismiss = { showQuickPanel = false },
            onOpenConnect = { subRoute = SubRoute.CONNECT },
            onDisconnect = { scope.launch { app.sessionManager.disconnect() } },
            onAdvertZeroHop = { scope.launch { app.sessionManager.sendSelfAdvert(flood = false) } },
            onAdvertFlood = { scope.launch { app.sessionManager.sendSelfAdvert(flood = true) } },
            onRefreshTelemetry = { scope.launch { app.sessionManager.refreshTelemetrySnapshot() } },
            onOpenThemes = { subRoute = SubRoute.THEMES }
        )
    }
}
