package com.cairn.meshcore

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.cairn.meshcore.ui.components.ZeroHopRepeatersSheet
import com.cairn.meshcore.data.update.AppReleaseInfo
import com.cairn.meshcore.data.update.GitHubUpdater
import com.cairn.meshcore.data.update.InstallLaunchResult
import com.cairn.meshcore.data.update.UpdateCheckResult
import com.cairn.meshcore.data.update.UpdateCheckWorker
import com.cairn.meshcore.ui.components.CairnTab
import com.cairn.meshcore.ui.components.NewCompanionWizardDialog
import com.cairn.meshcore.ui.components.QuickPanelSheet
import com.cairn.meshcore.ui.components.UpdateAvailableDialog
import com.cairn.meshcore.ui.components.UpdateSettingsDialog
import com.cairn.meshcore.ui.components.WhatsNewDialog
import com.cairn.meshcore.ui.screens.BackupDialog
import com.cairn.meshcore.ui.screens.NotificationsSettingsScreen
import com.cairn.meshcore.ui.components.WhatsNewEntry
import com.cairn.meshcore.ui.components.parseLatestWhatsNew
import com.cairn.meshcore.ui.components.tabColorFor
import com.cairn.meshcore.ui.components.tabLabelFor
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.i18n.stringsForTag
import com.cairn.meshcore.data.chat.ChatHelpers
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.ui.screens.ChannelSortMode
import com.cairn.meshcore.ui.screens.ChatThreadScreen
import com.cairn.meshcore.ui.screens.ChatsScreen
import com.cairn.meshcore.ui.screens.ConnectScreen
import com.cairn.meshcore.ui.screens.ConversationSummary
import com.cairn.meshcore.ui.screens.HomeScreen
import com.cairn.meshcore.ui.screens.MapScreen
import com.cairn.meshcore.ui.screens.MessageRoutePreview
import com.cairn.meshcore.ui.screens.NodeDetailSheet
import com.cairn.meshcore.ui.screens.NodeFilterState
import com.cairn.meshcore.ui.screens.NodesScreen
import com.cairn.meshcore.ui.screens.QrDisplaySheet
import com.cairn.meshcore.ui.screens.QuickRepliesScreen
import com.cairn.meshcore.ui.screens.RadioSettingsScreen
import com.cairn.meshcore.ui.screens.RegionsScreen
import com.cairn.meshcore.ui.screens.RepeaterAdminScreen
import com.cairn.meshcore.ui.screens.SettingsScreen
import com.cairn.meshcore.ui.screens.SpectrumScreen
import com.cairn.meshcore.ui.screens.ThemePickerScreen
import com.cairn.meshcore.ui.screens.buildConversationSummaries
import com.cairn.meshcore.ui.theme.CairnTheme
import com.cairn.meshcore.ui.theme.CairnThemeId
import com.cairn.meshcore.ui.theme.LocalCairnColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class SubRoute {
    NONE, CONNECT, THEMES, QUICK_REPLIES, RADIO_SETTINGS, REPEATER_ADMIN, SPECTRUM, REGIONS, NOTIFICATIONS
}

class MainActivity : ComponentActivity() {
    private val pendingOpenConversationKey = MutableStateFlow<String?>(null)
    private val pendingOpenMessageId = MutableStateFlow<String?>(null)
    private val pendingUpdateCheck = MutableStateFlow(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("open_conversation_key")?.let { key ->
            pendingOpenConversationKey.value = key
            pendingOpenMessageId.value = intent.getStringExtra("open_message_id")
            (application as? CoreFieldApp)?.sessionManager?.cancelNotificationForConversation(key)
        }
        if (intent.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATE_CHECK, false)) {
            pendingUpdateCheck.value = true
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.getStringExtra("open_conversation_key")?.let { key ->
            pendingOpenConversationKey.value = key
            pendingOpenMessageId.value = intent?.getStringExtra("open_message_id")
            (application as? CoreFieldApp)?.sessionManager?.cancelNotificationForConversation(key)
        }
        if (intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATE_CHECK, false) == true) {
            pendingUpdateCheck.value = true
        }

        val app = application as CoreFieldApp

        setContent {
            val windowSize = calculateWindowSizeClass(this)
            val isWide = windowSize.widthSizeClass != WindowWidthSizeClass.Compact

            val prefs by app.settingsDataStore.preferences.collectAsStateWithLifecycle(AppPreferences())
            val activeProfileId = prefs.activeProfileId
            val session by app.sessionManager.state.collectAsStateWithLifecycle()
            val contacts by remember(activeProfileId) {
                app.database.contactDao().observeAll(activeProfileId)
            }.collectAsStateWithLifecycle(emptyList())
            val channels by remember(activeProfileId) {
                app.database.channelDao().observeAll(activeProfileId)
            }.collectAsStateWithLifecycle(emptyList())
            val messages by remember(activeProfileId) {
                app.database.messageDao().observeRecent(activeProfileId)
            }.collectAsStateWithLifecycle(emptyList())
            val unreadCount by remember(activeProfileId) {
                app.database.messageDao().observeUnreadCount(activeProfileId)
            }.collectAsStateWithLifecycle(0)
            val packets by remember(activeProfileId) {
                app.database.packetLogDao().observeRecent(activeProfileId)
            }.collectAsStateWithLifecycle(emptyList())
            val batteryHistory by remember(activeProfileId) {
                app.database.batteryDao().observeRecent(activeProfileId)
            }.collectAsStateWithLifecycle(emptyList())

            val themeId = CairnThemeId.fromId(prefs.themeId)
            val strings = stringsForTag(prefs.languageTag)

            LaunchedEffect(prefs.keepScreenOn) {
                if (prefs.keepScreenOn) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(prefs.backgroundServiceEnabled, session.isConnected) {
                if (prefs.backgroundServiceEnabled && session.isConnected) {
                    MeshForegroundService.start(this@MainActivity)
                } else if (!prefs.backgroundServiceEnabled) {
                    MeshForegroundService.stop(this@MainActivity)
                }
            }

            // Auto-reconnect on app restart if enabled and last device is saved
            LaunchedEffect(Unit) {
                val p = app.settingsDataStore.preferences.first()
                if (p.autoReconnect && !app.sessionManager.state.value.isConnected) {
                    when (p.lastTransportType) {
                        "BLE" -> if (p.lastBleAddress.isNotBlank()) {
                            app.sessionManager.connectWith(isReconnect = true) {
                                BleRadioTransport(app, p.lastBleAddress, p.lastBleName.ifBlank { p.lastBleAddress })
                            }
                        }
                        "TCP" -> if (p.lastTcpHost.isNotBlank()) {
                            app.sessionManager.connectWith(isReconnect = true) {
                                TcpRadioTransport(p.lastTcpHost, p.lastTcpPort)
                            }
                        }
                    }
                }
            }

            val openKey by pendingOpenConversationKey.collectAsStateWithLifecycle()
            val openMsgId by pendingOpenMessageId.collectAsStateWithLifecycle()
            val forceUpdateCheck by pendingUpdateCheck.collectAsStateWithLifecycle()

            CairnTheme(
                themeId = themeId,
                messageFontId = prefs.messageFontId,
                messageFontSizeSp = prefs.messageFontSizeSp
            ) {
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
                        batteryHistory = batteryHistory,
                        openConversationKey = openKey,
                        openMessageId = openMsgId,
                        onConsumedOpenConversationKey = {
                            pendingOpenConversationKey.value = null
                            pendingOpenMessageId.value = null
                        },
                        forceUpdateCheck = forceUpdateCheck,
                        onConsumedUpdateCheck = { pendingUpdateCheck.value = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun CairnRootContent(
    isWide: Boolean,
    app: CoreFieldApp,
    prefs: AppPreferences,
    session: com.cairn.meshcore.data.session.RadioSessionState,
    contacts: List<com.cairn.meshcore.data.local.ContactEntity>,
    channels: List<com.cairn.meshcore.data.local.ChannelEntity>,
    messages: List<com.cairn.meshcore.data.local.MessageEntity>,
    unreadCount: Int,
    packets: List<com.cairn.meshcore.data.local.PacketLogEntity>,
    batteryHistory: List<com.cairn.meshcore.data.local.BatterySampleEntity>,
    openConversationKey: String? = null,
    openMessageId: String? = null,
    onConsumedOpenConversationKey: () -> Unit = {},
    forceUpdateCheck: Boolean = false,
    onConsumedUpdateCheck: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val c = LocalCairnColors.current
    val s = LocalCairnStrings.current
    val isPolish = prefs.languageTag.startsWith("pl")
    val activeProfileId = prefs.activeProfileId
    val rootContext = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                rootContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var selectedTab by remember { mutableStateOf(CairnTab.HOME) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var showQuickPanel by remember { mutableStateOf(false) }
    var showBatterySettingsDialog by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    var whatsNewEntry by remember { mutableStateOf<WhatsNewEntry?>(null) }
    var showUpdateSettingsDialog by remember { mutableStateOf(false) }
    var showManualSetupWizard by remember { mutableStateOf(false) }
    var showOnboardingBackupDialog by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf(0) }
    var updateErrorText by remember { mutableStateOf<String?>(null) }

    fun runUpdateCheck(manual: Boolean) {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        if (manual) updateStatusText = null
        scope.launch {
            val res = GitHubUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            app.settingsDataStore.setLastUpdateCheckMs(System.currentTimeMillis())
            isCheckingUpdate = false
            when (res) {
                is UpdateCheckResult.Available -> {
                    val skipped = app.settingsDataStore.preferences.first().dismissedUpdateTag
                    if (manual || res.release.tagName != skipped) {
                        availableUpdate = res.release
                        updateErrorText = null
                        updateDownloadProgress = 0
                        showUpdateSettingsDialog = false
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    if (manual) {
                        updateStatusText = if (isPolish) {
                            "Masz najnowszą wersję (${res.latestTag})."
                        } else {
                            "You are on the latest version (${res.latestTag})."
                        }
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        updateStatusText = if (isPolish) {
                            "Błąd sprawdzania: ${res.message}"
                        } else {
                            "Check failed: ${res.message}"
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(prefs.autoUpdateEnabled, prefs.autoUpdateIntervalHours) {
        UpdateCheckWorker.schedule(
            context = app,
            enabled = prefs.autoUpdateEnabled,
            intervalHours = prefs.autoUpdateIntervalHours
        )
    }

    LaunchedEffect(forceUpdateCheck) {
        if (forceUpdateCheck) {
            onConsumedUpdateCheck()
            runUpdateCheck(manual = true)
        }
    }

    LaunchedEffect(Unit) {
        val initial = app.settingsDataStore.preferences.first()
        if (initial.autoUpdateEnabled) {
            val intervalMs = initial.autoUpdateIntervalHours.coerceIn(1, 24) * 3_600_000L
            if (System.currentTimeMillis() - initial.lastUpdateCheckMs >= intervalMs) {
                runUpdateCheck(manual = false)
            }
        }
    }

    LaunchedEffect(Unit) {
        val initial = app.settingsDataStore.preferences.first()
        if (initial.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
            val raw = runCatching {
                app.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
            }.getOrDefault("")
            val parsed = parseLatestWhatsNew(raw, BuildConfig.VERSION_NAME)
            if (parsed != null) {
                whatsNewEntry = parsed
                showWhatsNewDialog = true
            } else {
                app.settingsDataStore.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
            }
        }
    }
    var showZeroHopSheet by remember { mutableStateOf(false) }
    var activeConversationKey by remember { mutableStateOf<String?>(null) }
    var pendingConversation by remember { mutableStateOf<ConversationSummary?>(null) }
    var focusedMapContactKey by remember { mutableStateOf<String?>(null) }
    var highlightedMapRoute by remember { mutableStateOf<MessageRoutePreview?>(null) }
    var mapReturnTab by remember { mutableStateOf<CairnTab?>(null) }
    var selectedRegionKey by remember { mutableStateOf<String?>(null) }
    var adminTargetContact by remember { mutableStateOf<com.cairn.meshcore.data.local.ContactEntity?>(null) }
    var inspectedMentionContact by remember { mutableStateOf<com.cairn.meshcore.data.local.ContactEntity?>(null) }
    var targetScrollMessageId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefs.activeProfileId) {
        activeConversationKey = null
        pendingConversation = null
        adminTargetContact = null
        inspectedMentionContact = null
        targetScrollMessageId = null
    }
    var inspectedMentionQr by remember { mutableStateOf<Pair<String, String>?>(null) }
    var joinChannelPromptName by remember { mutableStateOf<String?>(null) }
    var nodeFilterState by remember { mutableStateOf(NodeFilterState()) }

    val summaries = remember(contacts, channels, messages, session.selfInfo?.nodeName) {
        buildConversationSummaries(contacts, channels, messages, session.selfInfo?.nodeName)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var inForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> inForeground = true
                Lifecycle.Event.ON_PAUSE -> inForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(inForeground, selectedTab, subRoute, activeConversationKey) {
        val openChatKey = if (subRoute == SubRoute.NONE && selectedTab == CairnTab.CHATS) {
            activeConversationKey
        } else null
        app.sessionManager.setUiContext(inForeground, openChatKey)
        if (openChatKey != null) {
            app.sessionManager.cancelNotificationForConversation(openChatKey)
        }
    }

    LaunchedEffect(openConversationKey, summaries) {
        val key = openConversationKey ?: return@LaunchedEffect
        val existing = summaries.firstOrNull { it.key == key }
        if (existing != null) {
            pendingConversation = existing
        } else if (key.startsWith("ch:")) {
            val idx = key.removePrefix("ch:").toIntOrNull()
            val ch = idx?.let { i -> channels.firstOrNull { it.index == i } }
            pendingConversation = ConversationSummary(
                key = key,
                title = ch?.let { if (it.name.startsWith("#")) it.name else "#${it.name}" } ?: "#$idx",
                isChannel = true,
                isPublicChannel = idx == 0,
                isRoom = false,
                isMuted = ch?.isMuted ?: false,
                lastMessage = null,
                unreadCount = 0,
                contact = null,
                channel = ch
            )
        } else {
            val contact = contacts.firstOrNull { it.prefixHex == key || it.publicKeyHex == key }
            pendingConversation = ConversationSummary(
                key = key,
                title = contact?.name ?: key.take(8),
                isChannel = false,
                isPublicChannel = false,
                isRoom = contact?.typeCode == 3,
                isMuted = false,
                lastMessage = null,
                unreadCount = 0,
                contact = contact,
                channel = null
            )
        }
        activeConversationKey = key
        targetScrollMessageId = openMessageId
        subRoute = SubRoute.NONE
        selectedTab = CairnTab.CHATS
        onConsumedOpenConversationKey()
    }
    val activeConversation = remember(activeConversationKey, summaries, pendingConversation) {
        activeConversationKey?.let { key ->
            summaries.firstOrNull { it.key == key }
                ?: pendingConversation?.takeIf { it.key == key }
        }
    }
    val quickReplies = remember(prefs.quickRepliesRaw, isPolish) {
        ChatHelpers.decodeList(
            prefs.quickRepliesRaw,
            if (isPolish) ChatHelpers.defaultQuickRepliesPl else ChatHelpers.defaultQuickRepliesEn
        )
    }
    val recentEmojis = remember(prefs.recentEmojisRaw) {
        ChatHelpers.decodeList(prefs.recentEmojisRaw, ChatHelpers.defaultQuickEmojis)
    }

    BackHandler(enabled = subRoute != SubRoute.NONE || activeConversation != null || selectedTab != CairnTab.HOME) {
        when {
            subRoute == SubRoute.REGIONS && selectedRegionKey != null -> selectedRegionKey = null
            subRoute != SubRoute.NONE -> subRoute = SubRoute.NONE
            selectedTab == CairnTab.MAP && mapReturnTab != null -> {
                selectedTab = mapReturnTab!!
                mapReturnTab = null
                highlightedMapRoute = null
            }
            activeConversation != null -> activeConversationKey = null
            else -> {
                if (selectedTab == CairnTab.MAP) highlightedMapRoute = null
                selectedTab = CairnTab.HOME
            }
        }
    }

    val title = when (subRoute) {
        SubRoute.CONNECT -> s.settingsConnect
        SubRoute.THEMES -> s.themeTitle
        SubRoute.QUICK_REPLIES -> if (isPolish) "Szybkie odpowiedzi" else "Quick replies"
        SubRoute.RADIO_SETTINGS -> if (isPolish) "Ustawienia radia" else "Radio settings"
        SubRoute.REPEATER_ADMIN -> adminTargetContact?.name ?: "Admin"
        SubRoute.SPECTRUM -> "Spectrum"
        SubRoute.REGIONS -> {
            val base = if (isPolish) "Regiony" else "Regions"
            if (selectedRegionKey != null) "$base · $selectedRegionKey" else base
        }
        SubRoute.NOTIFICATIONS -> if (isPolish) "Powiadomienia" else "Notifications"
        SubRoute.NONE -> when {
            selectedTab == CairnTab.CHATS && activeConversation != null -> activeConversation.title
            selectedTab == CairnTab.HOME -> session.selfInfo?.nodeName ?: "CoreField"
            else -> tabLabelFor(selectedTab)
        }
    }
    val tabColor = tabColorFor(selectedTab)
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .imePadding()
    ) {
        CairnStatusBar(
            title = title,
            tabColor = tabColor,
            session = session,
            rfPulseFlow = app.sessionManager.rfPulse,
            canNavigateBack = subRoute != SubRoute.NONE ||
                (selectedTab == CairnTab.CHATS && activeConversation != null) ||
                (selectedTab == CairnTab.MAP && mapReturnTab != null),
            showAntenna = subRoute == SubRoute.NONE && selectedTab == CairnTab.HOME,
            onAntennaClick = { showZeroHopSheet = true },
            onBackClick = {
                when {
                    subRoute == SubRoute.REGIONS && selectedRegionKey != null -> selectedRegionKey = null
                    subRoute != SubRoute.NONE -> subRoute = SubRoute.NONE
                    selectedTab == CairnTab.MAP && mapReturnTab != null -> {
                        selectedTab = mapReturnTab!!
                        mapReturnTab = null
                        highlightedMapRoute = null
                    }
                    else -> activeConversationKey = null
                }
            },
            onBarClick = { showQuickPanel = true }
        )

        androidx.compose.animation.AnimatedVisibility(visible = session.isSyncing) {
            val animProgress by androidx.compose.animation.core.animateFloatAsState(
                targetValue = session.syncProgress.coerceIn(0f, 1f),
                label = "syncProgress"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surface)
            ) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { animProgress },
                    color = c.accent,
                    trackColor = c.surfaceAlt,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                ) {
                    androidx.compose.material3.Text(
                        text = session.syncStageLabel.ifBlank {
                            if (isPolish) "Synchronizacja…" else "Syncing…"
                        },
                        style = com.cairn.meshcore.ui.theme.LocalCairnTypography.current.monoData,
                        color = c.accent
                    )
                    androidx.compose.material3.Text(
                        text = "${(animProgress * 100).toInt()}%",
                        style = com.cairn.meshcore.ui.theme.LocalCairnTypography.current.monoData,
                        color = c.textSecondary
                    )
                }
            }
        }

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
                        activeConversationKey = null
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
                        savedCompanions = remember(prefs.savedCompanionsRaw) { prefs.parsedSavedCompanions() },
                        activeProfileId = prefs.activeProfileId,
                        onConnectSaved = { entry ->
                            scope.launch {
                                when (entry.transportType) {
                                    "BLE" -> if (entry.addressOrHost.isNotBlank()) {
                                        app.settingsDataStore.saveLastBle(entry.addressOrHost, entry.name)
                                        app.sessionManager.connectWith {
                                            BleRadioTransport(app, entry.addressOrHost, entry.name)
                                        }
                                        subRoute = SubRoute.NONE
                                    }
                                    "TCP_WIFI" -> if (entry.addressOrHost.isNotBlank()) {
                                        app.settingsDataStore.saveLastTcp(entry.addressOrHost, entry.port)
                                        app.sessionManager.connectWith {
                                            TcpRadioTransport(entry.addressOrHost, entry.port)
                                        }
                                        subRoute = SubRoute.NONE
                                    }
                                    "DEMO" -> {
                                        app.sessionManager.connectWith { DemoRadioTransport() }
                                        subRoute = SubRoute.NONE
                                    }
                                }
                            }
                        },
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
                        isPolish = isPolish,
                        onSelectTheme = { id ->
                            scope.launch { app.settingsDataStore.setThemeId(id.id) }
                        }
                    )

                    SubRoute.QUICK_REPLIES -> QuickRepliesScreen(
                        currentReplies = quickReplies,
                        isPolish = isPolish,
                        onSave = { updated ->
                            scope.launch {
                                app.settingsDataStore.setQuickReplies(updated)
                                subRoute = SubRoute.NONE
                            }
                        }
                    )

                    SubRoute.NOTIFICATIONS -> NotificationsSettingsScreen(
                        prefs = prefs,
                        isPolish = isPolish,
                        onToggleNotifyDm = { en ->
                            scope.launch { app.settingsDataStore.setNotifyDm(en) }
                        },
                        onToggleNotifyChannel = { en ->
                            scope.launch { app.settingsDataStore.setNotifyChannel(en) }
                        },
                        onToggleNotifyMentions = { en ->
                            scope.launch { app.settingsDataStore.setNotifyMentions(en) }
                        },
                        onToggleNotifyReconnectMessages = { en ->
                            scope.launch { app.settingsDataStore.setNotifyReconnectMessages(en) }
                        },
                        onToggleNotifyAdverts = { en ->
                            scope.launch { app.settingsDataStore.setNotifyAdverts(en) }
                        },
                        onToggleNotifyLowBattery = { en ->
                            scope.launch {
                                app.settingsDataStore.setBatteryConfig(
                                    prefs.batteryType,
                                    prefs.batteryCapacityMah,
                                    en,
                                    prefs.lowBatteryThresholdPct
                                )
                            }
                        },
                        onToggleNotifyUpdates = { en ->
                            scope.launch {
                                app.settingsDataStore.setAutoUpdateConfig(en, prefs.autoUpdateIntervalHours)
                            }
                        },
                        onSaveCustomNotifications = { en, patternsRaw ->
                            scope.launch {
                                app.settingsDataStore.setCustomNotificationConfig(en, patternsRaw)
                            }
                        }
                    )

                    SubRoute.RADIO_SETTINGS -> RadioSettingsScreen(
                        session = session,
                        batteryHistory = batteryHistory,
                        pathHashMode = prefs.pathHashMode,
                        isPolish = isPolish,
                        onLoadConfig = {
                            scope.launch { app.sessionManager.loadAutoAddAndScope() }
                        },
                        onSaveLora = { f, bw, sf, cr, tx ->
                            scope.launch { app.sessionManager.setRadioParams(f, bw, sf, cr, tx) }
                        },
                        onSetPathHashMode = { mode ->
                            scope.launch { app.sessionManager.setPathHashMode(mode) }
                        },
                        onSaveIdentity = { name, lat, lon, manualAdd, locPolicy ->
                            scope.launch { app.sessionManager.setAdvertIdentity(name, lat, lon, manualAdd, locPolicy) }
                        },
                        onSaveAutoAdd = { flags, maxHops ->
                            scope.launch { app.sessionManager.setAutoAddConfig(flags, maxHops) }
                        },
                        onSaveDefaultScope = { region ->
                            scope.launch { app.sessionManager.setDefaultFloodScope(region) }
                        },
                        onSyncClock = {
                            scope.launch { app.sessionManager.syncDeviceClock() }
                        },
                        onSetPin = { pin ->
                            scope.launch { app.sessionManager.setDevicePin(pin) }
                        },
                        onRunLocalCli = { cmd ->
                            scope.launch { app.sessionManager.runLocalCli(cmd) }
                        },
                        onReboot = {
                            scope.launch { app.sessionManager.rebootRadio() }
                        },
                        onFactoryReset = {
                            scope.launch { app.sessionManager.factoryResetRadio() }
                        },
                        onOpenSetupWizard = {
                            showManualSetupWizard = true
                        },
                        contactsCount = contacts.size,
                        onResyncContacts = {
                            scope.launch { app.sessionManager.resyncContactsNow() }
                        },
                        autoAdvertOnConnect = prefs.autoAdvertOnConnect,
                        lastAutoAdvertMs = prefs.lastAutoAdvertMs,
                        onSetAutoAdvertOnConnect = { enabled ->
                            scope.launch { app.settingsDataStore.setAutoAdvertOnConnect(enabled) }
                        },
                        usePhoneLocationForAdvert = prefs.usePhoneLocationForAdvert,
                        advertIntervalMinutes = prefs.advertIntervalMinutes,
                        advertLocationFuzzMeters = prefs.advertLocationFuzzMeters,
                        onSetAdvertLocationAndInterval = { usePhone, intervalMin, fuzzM ->
                            scope.launch {
                                app.settingsDataStore.setAdvertLocationAndInterval(usePhone, intervalMin, fuzzM)
                            }
                        }
                    )

                    SubRoute.REPEATER_ADMIN -> {
                        val target = adminTargetContact
                        if (target != null) {
                            RepeaterAdminScreen(
                                contact = target,
                                session = session,
                                isPolish = isPolish,
                                onLogin = { pw ->
                                    scope.launch { app.sessionManager.loginRoom(target, pw) }
                                },
                                onRequestStatus = {
                                    scope.launch { app.sessionManager.requestRepeaterStatus(target) }
                                },
                                onRequestTelemetry = {
                                    scope.launch { app.sessionManager.requestRepeaterTelemetry(target) }
                                },
                                onSendCli = { cmd ->
                                    scope.launch { app.sessionManager.sendRepeaterCli(target, cmd) }
                                }
                            )
                        }
                    }

                    SubRoute.SPECTRUM -> SpectrumScreen(
                        session = session,
                        recentPackets = packets,
                        isPolish = isPolish
                    )

                    SubRoute.REGIONS -> {
                        val savedRegions = remember(prefs.savedRegionsRaw) {
                            prefs.savedRegionsRaw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                        }
                        RegionsScreen(
                            savedRegions = savedRegions,
                            defaultRegion = prefs.defaultFloodScope,
                            channels = channels,
                            isPolish = isPolish,
                            selectedRegion = selectedRegionKey,
                            onSelectRegion = { selectedRegionKey = it },
                            onAddRegion = { region ->
                                scope.launch {
                                    app.settingsDataStore.setSavedRegions(savedRegions + region)
                                }
                            },
                            onRemoveRegion = { region ->
                                scope.launch {
                                    app.settingsDataStore.setSavedRegions(savedRegions.filterNot { it.equals(region, ignoreCase = true) })
                                    if (prefs.defaultFloodScope.equals(region, ignoreCase = true)) {
                                        app.sessionManager.setDefaultFloodScope("")
                                    }
                                    channels.filter { it.scopeRegion.equals(region, ignoreCase = true) }.forEach { ch ->
                                        app.database.channelDao().setScope(activeProfileId, ch.index, null)
                                    }
                                }
                            },
                            onSetDefaultRegion = { region ->
                                scope.launch {
                                    app.sessionManager.setDefaultFloodScope(region)
                                    if (region.isNotBlank() && savedRegions.none { it.equals(region, ignoreCase = true) }) {
                                        app.settingsDataStore.setSavedRegions(savedRegions + region)
                                    }
                                }
                            },
                            onAssignChannelRegion = { chIdx, region ->
                                scope.launch {
                                    app.database.channelDao().setScope(activeProfileId, chIdx, region)
                                    app.settingsDataStore.saveChannelScope(activeProfileId, chIdx, region)
                                }
                            }
                        )
                    }

                    SubRoute.NONE -> when (selectedTab) {
                        CairnTab.HOME -> HomeScreen(
                            isWideScreen = isWide,
                            layoutStyle = com.cairn.meshcore.ui.theme.HomeLayoutStyle.fromId(prefs.homeLayoutStyle),
                            session = session,
                            contacts = contacts,
                            recentMessages = messages,
                            unreadCount = unreadCount,
                            recentPackets = packets,
                            batteryHistory = batteryHistory,
                            nodeFilterState = nodeFilterState,
                            onUpdateNodeFilter = { nodeFilterState = it },
                            onNavigateTab = { tab ->
                                selectedTab = tab
                                if (tab == CairnTab.NODES) app.sessionManager.clearNewAdverts()
                            },
                            onOpenConnect = { subRoute = SubRoute.CONNECT },
                            onOpenQuickPanel = { showQuickPanel = true },
                            onOpenSpectrum = { subRoute = SubRoute.SPECTRUM },
                            onOpenSelfOnMap = {
                                focusedMapContactKey = "SELF"
                                selectedTab = CairnTab.MAP
                            },
                            onOpenMentionMessage = { msg ->
                                targetScrollMessageId = msg.id
                                activeConversationKey = msg.conversationKey
                                selectedTab = CairnTab.CHATS
                            },
                            onOpenBatterySettings = { showBatterySettingsDialog = true },
                            onSaveGpsLocation = { lat, lon ->
                                scope.launch { app.sessionManager.setSelfLocation(lat, lon) }
                            }
                        )
                        CairnTab.CHATS -> {
                            val currentConv = activeConversation
                            if (currentConv == null) {
                                ChatsScreen(
                                    contacts = contacts,
                                    channels = channels,
                                    messages = messages,
                                    selfName = session.selfInfo?.nodeName,
                                    isPolish = isPolish,
                                    channelSortMode = ChannelSortMode.fromCode(prefs.channelSortMode),
                                    channelManualOrder = remember(prefs.channelManualOrderRaw) {
                                        prefs.channelManualOrderRaw.split(",").mapNotNull { it.trim().toIntOrNull() }
                                    },
                                    favoriteChannelIndices = remember(prefs.favoriteChannelIndicesRaw) {
                                        prefs.favoriteChannelIndicesRaw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                                    },
                                    onChangeChannelSortMode = { mode ->
                                        scope.launch { app.settingsDataStore.setChannelSortMode(mode.name) }
                                    },
                                    onUpdateChannelManualOrder = { order ->
                                        scope.launch { app.settingsDataStore.setChannelManualOrder(order) }
                                    },
                                    onToggleFavoriteChannel = { idx ->
                                        scope.launch { app.settingsDataStore.toggleFavoriteChannel(idx) }
                                    },
                                    onAdvertZeroHop = {
                                        scope.launch { app.sessionManager.sendSelfAdvert(flood = false) }
                                    },
                                    onAdvertFlood = {
                                        scope.launch { app.sessionManager.sendSelfAdvert(flood = true) }
                                    },
                                    onOpenSettings = { selectedTab = CairnTab.SETTINGS },
                                    onOpenConversation = { summary ->
                                        pendingConversation = summary
                                        activeConversationKey = summary.key
                                    },
                                    onJoinChannel = { name, secret ->
                                        scope.launch { app.sessionManager.joinChannel(name, secret) }
                                    },
                                    onMarkAllRead = {
                                        app.sessionManager.cancelAllMessageNotifications()
                                        scope.launch { app.database.messageDao().markAllRead(activeProfileId) }
                                    },
                                    onToggleMuteChannel = { idx, muted ->
                                        scope.launch {
                                            app.database.channelDao().setMuted(activeProfileId, idx, muted)
                                            app.settingsDataStore.saveChannelMuted(activeProfileId, idx, muted)
                                        }
                                    },
                                    onLeaveChannel = { idx ->
                                        scope.launch { app.sessionManager.leaveChannel(idx) }
                                    },
                                    onDeleteConversation = { key ->
                                        scope.launch { app.database.messageDao().deleteConversation(activeProfileId, key) }
                                    }
                                )
                            } else {
                                val threadMessages by remember(activeProfileId, currentConv.key) {
                                    app.database.messageDao().observeConversation(activeProfileId, currentConv.key)
                                }.collectAsStateWithLifecycle(emptyList())
                                ChatThreadScreen(
                                    conversation = currentConv,
                                    messages = threadMessages,
                                    selfName = session.selfInfo?.nodeName,
                                    selfInfo = session.selfInfo,
                                    recentEmojis = recentEmojis,
                                    contacts = contacts,
                                    pathHashBytes = (prefs.pathHashMode + 1).coerceIn(1, 3),
                                    defaultScopeRegion = prefs.defaultFloodScope.ifBlank { null },
                                    spamConfig = com.cairn.meshcore.data.chat.SpamFilterConfig(
                                        enabled = prefs.spamFilterEnabled,
                                        blockDuplicates = prefs.spamBlockDuplicates,
                                        blockLinks = prefs.spamBlockLinks,
                                        blockedKeywordsRaw = prefs.spamBlockedKeywordsRaw
                                    ),
                                    isPolish = isPolish,
                                    onMarkRead = {
                                        app.sessionManager.cancelNotificationForConversation(currentConv.key)
                                        scope.launch {
                                            app.database.messageDao().markConversationRead(activeProfileId, currentConv.key)
                                        }
                                    },
                                    onSendText = { text, replyTo ->
                                        scope.launch {
                                            if (currentConv.isChannel) {
                                                val chIdx = currentConv.channel?.index ?: 0
                                                app.sessionManager.sendChannelMessage(chIdx, text, replyTo)
                                            } else {
                                                val contact = currentConv.contact
                                                if (contact != null) {
                                                    app.sessionManager.sendDirectMessage(contact, text, replyTo)
                                                }
                                            }
                                        }
                                    },
                                    onResend = { msg ->
                                        scope.launch { app.sessionManager.resendMessage(msg) }
                                    },
                                    onReact = { msg, emoji ->
                                        scope.launch {
                                            val updatedEmojis = (listOf(emoji) + recentEmojis).distinct().take(12)
                                            app.settingsDataStore.setRecentEmojis(updatedEmojis)
                                            app.sessionManager.sendReaction(
                                                conversationKey = currentConv.key,
                                                isChannel = currentConv.isChannel,
                                                targetMessage = msg,
                                                emoji = emoji
                                            )
                                        }
                                    },
                                    onDeleteMessage = { msg ->
                                        scope.launch { app.database.messageDao().deleteById(activeProfileId, msg.id) }
                                    },
                                    onCheckObservers = { packetHashHex ->
                                        val res = com.cairn.meshcore.data.network.ObserverLookupClient.lookupPacket(
                                            packetHashHex = packetHashHex,
                                            primaryUrl = prefs.observerApiUrl,
                                            fallbackEnabled = prefs.litescopeFallbackEnabled,
                                            fallbackUrl = prefs.litescopeFallbackUrl
                                        )
                                        if (res is com.cairn.meshcore.data.network.ObserverLookupResult.Success &&
                                            !res.data.usedFallback &&
                                            !res.data.scopeName.isNullOrBlank()
                                        ) {
                                            app.sessionManager.backfillScopeFromObserver(packetHashHex, res.data.scopeName)
                                        }
                                        res
                                    },
                                    onMentionClick = { nick ->
                                        val match = contacts.firstOrNull { it.name.equals(nick, ignoreCase = true) }
                                        if (match == null) {
                                            app.sessionManager.showNotice(
                                                if (isPolish) "Nie odebrano Advert od tego użytkownika" else "No Advert received from this user",
                                                isError = true
                                            )
                                        } else {
                                            inspectedMentionContact = match
                                        }
                                    },
                                    onOpenDirectChat = { nick ->
                                        val match = contacts.firstOrNull { it.name.equals(nick, ignoreCase = true) }
                                        if (match == null) {
                                            app.sessionManager.showNotice(
                                                if (isPolish) "Nie odebrano Advert od tego użytkownika" else "No Advert received from this user",
                                                isError = true
                                            )
                                        } else {
                                            val dmKey = match.prefixHex
                                            pendingConversation = summaries.firstOrNull {
                                                it.key == dmKey || it.key == match.publicKeyHex
                                            } ?: ConversationSummary(
                                                key = dmKey,
                                                title = match.name,
                                                isChannel = false,
                                                isPublicChannel = false,
                                                isRoom = match.typeCode == 3,
                                                isMuted = false,
                                                lastMessage = null,
                                                unreadCount = 0,
                                                contact = match,
                                                channel = null
                                            )
                                            activeConversationKey = dmKey
                                            selectedTab = CairnTab.CHATS
                                        }
                                    },
                                    onHashtagClick = { rawTag ->
                                        val normalized = if (rawTag.startsWith("#")) rawTag else "#$rawTag"
                                        val existing = channels.firstOrNull { ch ->
                                            val chName = if (ch.name.startsWith("#")) ch.name else "#${ch.name}"
                                            chName.equals(normalized, ignoreCase = true)
                                        }
                                        if (existing != null) {
                                            val key = "ch:${existing.index}"
                                            pendingConversation = summaries.firstOrNull { it.key == key }
                                            activeConversationKey = key
                                            selectedTab = CairnTab.CHATS
                                        } else {
                                            joinChannelPromptName = normalized
                                        }
                                    },
                                    onShowRouteOnMap = { msg ->
                                        val hashWidth = if (msg.pathHashBytes in 1..3) msg.pathHashBytes else (prefs.pathHashMode + 1).coerceIn(1, 3)
                                        val readable = GeoHelpers.formatRouteReadable(msg.pathHex, hashWidth, contacts)
                                        val peer = currentConv.contact ?: contacts.firstOrNull {
                                            it.name.equals(msg.senderName, ignoreCase = true)
                                        }
                                        highlightedMapRoute = MessageRoutePreview(
                                            title = if (isPolish) "Trasa pakietu (${msg.senderName ?: currentConv.title})" else "Packet route",
                                            pathHex = msg.pathHex,
                                            pathHashBytes = hashWidth,
                                            peerLat = peer?.latitude,
                                            peerLon = peer?.longitude,
                                            readableRoute = readable,
                                            altPaths = msg.altPathsJson.split("|").filter { it.isNotEmpty() }
                                        )
                                        mapReturnTab = CairnTab.CHATS
                                        selectedTab = CairnTab.MAP
                                    },
                                    onResetPath = {
                                        val contact = currentConv.contact ?: return@ChatThreadScreen
                                        scope.launch { app.sessionManager.resetContactPath(contact) }
                                    },
                                    onDiscoverPath = {
                                        val contact = currentConv.contact ?: return@ChatThreadScreen
                                        scope.launch { app.sessionManager.discoverContactPath(contact) }
                                    },
                                    onLoginRoom = { pw ->
                                        val contact = currentConv.contact ?: return@ChatThreadScreen
                                        scope.launch { app.sessionManager.loginRoom(contact, pw) }
                                    },
                                    onSetChannelScope = { scopeName ->
                                        val chIdx = currentConv.channel?.index ?: return@ChatThreadScreen
                                        scope.launch {
                                            app.database.channelDao().setScope(activeProfileId, chIdx, scopeName)
                                            app.settingsDataStore.saveChannelScope(activeProfileId, chIdx, scopeName)
                                        }
                                    },
                                    onToggleMuteChannel = { muted ->
                                        val chIdx = currentConv.channel?.index ?: return@ChatThreadScreen
                                        scope.launch {
                                            app.database.channelDao().setMuted(activeProfileId, chIdx, muted)
                                            app.settingsDataStore.saveChannelMuted(activeProfileId, chIdx, muted)
                                        }
                                    },
                                    onClearConversation = {
                                        scope.launch {
                                            app.database.messageDao().deleteConversation(activeProfileId, currentConv.key)
                                        }
                                    },
                                    targetMessageId = targetScrollMessageId,
                                    onConsumedTargetMessage = { targetScrollMessageId = null }
                                )
                            }
                        }
                        CairnTab.NODES -> NodesScreen(
                            contacts = contacts,
                            packets = packets,
                            selfInfo = session.selfInfo,
                            lastTraceSummary = session.lastTraceSummary,
                            onClearTrace = { app.sessionManager.clearTraceSummary() },
                            isPolish = isPolish,
                            filterState = nodeFilterState,
                            onFilterStateChange = { nodeFilterState = it },
                            onOpenChat = { contact ->
                                val dmKey = contact.prefixHex
                                pendingConversation = summaries.firstOrNull {
                                    it.key == dmKey || it.key == contact.publicKeyHex
                                } ?: ConversationSummary(
                                    key = dmKey,
                                    title = contact.name,
                                    isChannel = false,
                                    isPublicChannel = false,
                                    isRoom = contact.typeCode == 3,
                                    isMuted = false,
                                    lastMessage = null,
                                    unreadCount = 0,
                                    contact = contact,
                                    channel = null
                                )
                                activeConversationKey = dmKey
                                selectedTab = CairnTab.CHATS
                            },
                            onShowOnMap = { contact ->
                                focusedMapContactKey = contact.publicKeyHex
                                selectedTab = CairnTab.MAP
                            },
                            onOpenAdmin = { contact ->
                                app.sessionManager.clearRepeaterAdminState()
                                adminTargetContact = contact
                                subRoute = SubRoute.REPEATER_ADMIN
                            },
                            onToggleFavorite = { contact ->
                                scope.launch { app.sessionManager.toggleFavorite(contact) }
                            },
                            onDiscoverPath = { contact ->
                                scope.launch { app.sessionManager.discoverContactPath(contact) }
                            },
                            onResetPath = { contact ->
                                scope.launch { app.sessionManager.resetContactPath(contact) }
                            },
                            onTracePath = { contact ->
                                scope.launch { app.sessionManager.tracePath(contact) }
                            },
                            onShareZeroHop = { contact ->
                                scope.launch { app.sessionManager.shareContactZeroHop(contact) }
                            },
                            onRemoveContact = { contact ->
                                scope.launch { app.sessionManager.removeContact(contact) }
                            },
                            onToggleBlock = { contact ->
                                scope.launch { app.sessionManager.setContactBlocked(contact, !contact.isBlocked) }
                            },
                            onExportUri = { contact ->
                                app.sessionManager.exportContactUri(contact)
                            },
                            onImportUri = { raw, name ->
                                app.sessionManager.importContactFromInput(raw, name)
                            }
                        )
                        CairnTab.MAP -> MapScreen(
                            contacts = contacts,
                            selfInfo = session.selfInfo,
                            prefs = prefs,
                            focusedContactKey = focusedMapContactKey,
                            highlightedRoute = highlightedMapRoute,
                            isPolish = isPolish,
                            onConsumeFocus = { focusedMapContactKey = null },
                            onClearHighlightedRoute = { highlightedMapRoute = null },
                            onSetTileSource = { src ->
                                scope.launch { app.settingsDataStore.setMapTileSource(src) }
                            },
                            onSetOfflinePath = { path ->
                                scope.launch { app.settingsDataStore.setOfflineTilesPath(path) }
                            },
                            onToggleRoutes = { show ->
                                scope.launch { app.settingsDataStore.setMapShowRoutes(show) }
                            },
                            onToggleOnlyFavorites = { only ->
                                scope.launch { app.settingsDataStore.setMapShowOnlyFavorites(only) }
                            },
                            onOpenChat = { contact ->
                                val dmKey = contact.prefixHex
                                pendingConversation = summaries.firstOrNull {
                                    it.key == dmKey || it.key == contact.publicKeyHex
                                } ?: ConversationSummary(
                                    key = dmKey,
                                    title = contact.name,
                                    isChannel = false,
                                    isPublicChannel = false,
                                    isRoom = contact.typeCode == 3,
                                    isMuted = false,
                                    lastMessage = null,
                                    unreadCount = 0,
                                    contact = contact,
                                    channel = null
                                )
                                activeConversationKey = dmKey
                                selectedTab = CairnTab.CHATS
                            },
                            onToggleFavorite = { contact ->
                                scope.launch { app.sessionManager.toggleFavorite(contact) }
                            },
                            onDiscoverPath = { contact ->
                                scope.launch { app.sessionManager.discoverContactPath(contact) }
                            },
                            onResetPath = { contact ->
                                scope.launch { app.sessionManager.resetContactPath(contact) }
                            },
                            onTracePath = { contact ->
                                scope.launch { app.sessionManager.tracePath(contact) }
                            },
                            onShareZeroHop = { contact ->
                                scope.launch { app.sessionManager.shareContactZeroHop(contact) }
                            },
                            onRemoveContact = { contact ->
                                scope.launch { app.sessionManager.removeContact(contact) }
                            }
                        )
                        CairnTab.SETTINGS -> SettingsScreen(
                            isWideScreen = isWide,
                            session = session,
                            prefs = prefs,
                            onOpenConnect = { subRoute = SubRoute.CONNECT },
                            onOpenRadioSettings = { subRoute = SubRoute.RADIO_SETTINGS },
                            onOpenRegions = { subRoute = SubRoute.REGIONS },
                            onOpenThemes = { subRoute = SubRoute.THEMES },
                            onSelectHomeLayout = { style ->
                                scope.launch { app.settingsDataStore.setHomeLayoutStyle(style) }
                            },
                            onToggleLanguage = { tag ->
                                scope.launch { app.settingsDataStore.setLanguageTag(tag) }
                            },
                            onToggleAutoReconnect = { en ->
                                scope.launch { app.settingsDataStore.setAutoReconnect(en) }
                            },
                            onToggleBackgroundService = { en ->
                                scope.launch { app.settingsDataStore.setBackgroundService(en) }
                            },
                            onToggleKeepScreenOn = { en ->
                                scope.launch { app.settingsDataStore.setKeepScreenOn(en) }
                            },
                            onToggleLocalContactArchive = { en ->
                                scope.launch { app.settingsDataStore.setLocalContactArchiveEnabled(en) }
                            },
                            onToggleAutoRetry = { en ->
                                scope.launch { app.settingsDataStore.setAutoRetry(en) }
                            },
                            onToggleAutoSyncClock = { en ->
                                scope.launch {
                                    app.settingsDataStore.setAutoSyncClock(en)
                                    if (en && session.isConnected) {
                                        app.sessionManager.syncDeviceClock()
                                    }
                                }
                            },
                            onToggleNotifyDm = { en ->
                                scope.launch { app.settingsDataStore.setNotifyDm(en) }
                            },
                            onToggleNotifyChannel = { en ->
                                scope.launch { app.settingsDataStore.setNotifyChannel(en) }
                            },
                            onToggleNotifyMentions = { en ->
                                scope.launch { app.settingsDataStore.setNotifyMentions(en) }
                            },
                            onToggleNotifyAdverts = { en ->
                                scope.launch { app.settingsDataStore.setNotifyAdverts(en) }
                            },
                            onOpenNotifications = {
                                subRoute = SubRoute.NOTIFICATIONS
                            },
                            blockedContacts = contacts.filter { it.isBlocked },
                            onUnblockContact = { contact ->
                                scope.launch { app.sessionManager.setContactBlocked(contact, false) }
                            },
                            onSaveSpamFilterConfig = { en, dup, links, kw ->
                                scope.launch { app.settingsDataStore.setSpamFilterConfig(en, dup, links, kw) }
                            },
                            onSaveBatteryConfig = { bType, capMah, notifyLow, threshPct ->
                                scope.launch {
                                    app.settingsDataStore.setBatteryConfig(bType, capMah, notifyLow, threshPct)
                                }
                            },
                            onSaveObserverConfig = { primaryUrl, fallbackEnabled, fallbackUrl ->
                                scope.launch {
                                    app.settingsDataStore.setObserverConfig(primaryUrl, fallbackEnabled, fallbackUrl)
                                }
                            },
                            onSaveMessageTypography = { fontId, fontSizeSp ->
                                scope.launch {
                                    app.settingsDataStore.setMessageTypography(fontId, fontSizeSp)
                                }
                            },
                            onOpenUpdates = {
                                updateStatusText = null
                                showUpdateSettingsDialog = true
                            },
                            onExportBackup = { kinds, pwd ->
                                app.sessionManager.exportBackupJson(kinds, pwd)
                            },
                            onRestoreBackup = { parsed, kinds ->
                                app.sessionManager.restoreBackup(parsed, kinds)
                            }
                        )
                    }
                }
            }
        }

        if (!isWide && !imeVisible && !(selectedTab == CairnTab.CHATS && activeConversation != null && subRoute == SubRoute.NONE)) {
            CairnBottomBar(
                selectedTab = selectedTab,
                unreadCount = unreadCount,
                newAdvertsCount = session.newAdvertCount,
                onSelect = { tab ->
                    subRoute = SubRoute.NONE
                    if (tab != CairnTab.MAP) {
                        mapReturnTab = null
                        highlightedMapRoute = null
                    }
                    activeConversationKey = null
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

    if (showBatterySettingsDialog) {
        com.cairn.meshcore.ui.screens.BatterySettingsDialog(
            prefs = prefs,
            isPolish = isPolish,
            onDismiss = { showBatterySettingsDialog = false },
            onSave = { bType, capMah, notifyLow, threshPct ->
                scope.launch {
                    app.settingsDataStore.setBatteryConfig(bType, capMah, notifyLow, threshPct)
                }
                showBatterySettingsDialog = false
            }
        )
    }

    val activeWhatsNew = whatsNewEntry
    if (showWhatsNewDialog && activeWhatsNew != null) {
        WhatsNewDialog(
            entry = activeWhatsNew,
            isPolish = isPolish,
            onDismiss = {
                showWhatsNewDialog = false
                scope.launch { app.settingsDataStore.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
            }
        )
    }

    val onboardingTarget = session.newCompanionProfile
    if (onboardingTarget != null || showManualSetupWizard) {
        val wizName = session.selfInfo?.nodeName
            ?: onboardingTarget?.second
            ?: ""
        NewCompanionWizardDialog(
            initialName = wizName,
            selfInfo = session.selfInfo,
            initialPathHashMode = prefs.pathHashMode,
            initialScopeRegion = session.defaultFloodScope.ifBlank { prefs.defaultFloodScope },
            isPolish = isPolish,
            onRestoreBackup = {
                app.sessionManager.dismissNewCompanionOnboarding()
                showManualSetupWizard = false
                showOnboardingBackupDialog = true
            },
            onApplySetup = { cfg ->
                runCatching {
                    val cur = session.selfInfo
                    app.sessionManager.setAdvertIdentity(
                        name = cfg.nodeName,
                        lat = cfg.lat ?: cur?.latitude,
                        lon = cfg.lon ?: cur?.longitude,
                        manualAdd = (cur?.manualAddContacts ?: 0) != 0,
                        locPolicy = cur?.advertLocPolicy ?: 0
                    )
                    if (cfg.freqHz != null && cfg.bwHz != null && cfg.sf != null && cfg.cr != null && cfg.txPowerDbm != null) {
                        app.sessionManager.setRadioParams(cfg.freqHz, cfg.bwHz, cfg.sf, cfg.cr, cfg.txPowerDbm)
                    }
                    app.sessionManager.setPathHashMode(cfg.pathHashMode)
                    if (cfg.defaultScopeRegion.isNotBlank() || session.defaultFloodScope.isNotBlank()) {
                        app.sessionManager.setDefaultFloodScope(cfg.defaultScopeRegion)
                    }
                    app.sessionManager.dismissNewCompanionOnboarding()
                    showManualSetupWizard = false
                    app.sessionManager.showNotice(
                        if (isPolish) "Zapisano konfigurację companiona" else "Companion setup saved",
                        isError = false
                    )
                    "OK"
                }
            },
            onSkip = {
                app.sessionManager.dismissNewCompanionOnboarding()
                showManualSetupWizard = false
            }
        )
    }

    if (showOnboardingBackupDialog) {
        BackupDialog(
            isConnected = session.isConnected,
            isPolish = isPolish,
            onDismiss = { showOnboardingBackupDialog = false },
            onExportBackup = { kinds, pwd ->
                app.sessionManager.exportBackupJson(kinds, pwd)
            },
            onRestoreBackup = { parsed, kinds ->
                app.sessionManager.restoreBackup(parsed, kinds)
            }
        )
    }

    if (showUpdateSettingsDialog) {
        UpdateSettingsDialog(
            prefs = prefs,
            isPolish = isPolish,
            isChecking = isCheckingUpdate,
            statusMessage = updateStatusText,
            onDismiss = { showUpdateSettingsDialog = false },
            onSave = { enabled, intervalHours ->
                scope.launch {
                    app.settingsDataStore.setAutoUpdateConfig(enabled, intervalHours)
                }
                showUpdateSettingsDialog = false
            },
            onCheckNow = { runUpdateCheck(manual = true) }
        )
    }

    availableUpdate?.let { release ->
        UpdateAvailableDialog(
            release = release,
            isPolish = isPolish,
            isDownloading = isDownloadingUpdate,
            downloadProgress = updateDownloadProgress,
            errorMessage = updateErrorText,
            onDownloadAndInstall = {
                isDownloadingUpdate = true
                updateDownloadProgress = 0
                updateErrorText = null
                scope.launch {
                    val dl = GitHubUpdater.downloadApk(app, release) { pct ->
                        updateDownloadProgress = pct
                    }
                    isDownloadingUpdate = false
                    dl.onSuccess { apkFile ->
                        val status = runCatching {
                            GitHubUpdater.launchApkInstaller(app, apkFile)
                        }.getOrElse { err ->
                            updateErrorText = err.message ?: "Failed to launch installer"
                            null
                        }
                        if (status == InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION) {
                            updateErrorText = if (isPolish) {
                                "Zezwól aplikacji na instalowanie z nieznanych źródeł, a potem stuknij ponownie."
                            } else {
                                "Allow installing from unknown sources, then tap again."
                            }
                        } else if (status == InstallLaunchResult.LAUNCHED) {
                            availableUpdate = null
                        }
                    }.onFailure { err ->
                        updateErrorText = err.message ?: (if (isPolish) "Błąd pobierania APK" else "APK download failed")
                    }
                }
            },
            onSkipVersion = {
                scope.launch { app.settingsDataStore.setDismissedUpdateTag(release.tagName) }
                availableUpdate = null
            },
            onDismiss = { availableUpdate = null }
        )
    }

    if (showZeroHopSheet) {
        ZeroHopRepeatersSheet(
            session = session,
            contacts = contacts,
            isPolish = isPolish,
            onDismiss = { showZeroHopSheet = false },
            onScanZeroHop = { app.sessionManager.scanZeroHopRepeaters() },
            onSelectContact = { contact ->
                showZeroHopSheet = false
                inspectedMentionContact = contact
            }
        )
    }

    inspectedMentionContact?.let { target ->
        val latest = contacts.firstOrNull { it.publicKeyHex == target.publicKeyHex } ?: target
        NodeDetailSheet(
            node = latest,
            allContacts = contacts,
            selfInfo = session.selfInfo,
            isPolish = isPolish,
            onDismiss = { inspectedMentionContact = null },
            onOpenChat = {
                inspectedMentionContact = null
                val dmKey = latest.prefixHex
                pendingConversation = summaries.firstOrNull {
                    it.key == dmKey || it.key == latest.publicKeyHex
                } ?: ConversationSummary(
                    key = dmKey,
                    title = latest.name,
                    isChannel = false,
                    isPublicChannel = false,
                    isRoom = latest.typeCode == 3,
                    isMuted = false,
                    lastMessage = null,
                    unreadCount = 0,
                    contact = latest,
                    channel = null
                )
                activeConversationKey = dmKey
                selectedTab = CairnTab.CHATS
            },
            onShowOnMap = {
                inspectedMentionContact = null
                focusedMapContactKey = latest.publicKeyHex
                selectedTab = CairnTab.MAP
            },
            onOpenAdmin = {
                inspectedMentionContact = null
                app.sessionManager.clearRepeaterAdminState()
                adminTargetContact = latest
                subRoute = SubRoute.REPEATER_ADMIN
            },
            onToggleFavorite = { scope.launch { app.sessionManager.toggleFavorite(latest) } },
            onDiscoverPath = { scope.launch { app.sessionManager.discoverContactPath(latest) } },
            onResetPath = { scope.launch { app.sessionManager.resetContactPath(latest) } },
            onTracePath = { scope.launch { app.sessionManager.tracePath(latest) } },
            onShareZeroHop = { scope.launch { app.sessionManager.shareContactZeroHop(latest) } },
            onShowQr = {
                scope.launch {
                    val uri = app.sessionManager.exportContactUri(latest)
                    if (uri != null) {
                        inspectedMentionQr = latest.name to uri
                    }
                }
            },
            onRemove = {
                inspectedMentionContact = null
                scope.launch { app.sessionManager.removeContact(latest) }
            },
            onToggleBlock = {
                scope.launch { app.sessionManager.setContactBlocked(latest, !latest.isBlocked) }
            }
        )
    }

    inspectedMentionQr?.let { (label, uri) ->
        QrDisplaySheet(
            title = label,
            uri = uri,
            isPolish = isPolish,
            onDismiss = { inspectedMentionQr = null }
        )
    }

    joinChannelPromptName?.let { chName ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { joinChannelPromptName = null },
            containerColor = c.surface,
            title = {
                androidx.compose.material3.Text(
                    text = if (isPolish) "Dołączyć do kanału $chName?" else "Join channel $chName?",
                    color = c.tabChats
                )
            },
            text = {
                androidx.compose.material3.Text(
                    text = if (isPolish) {
                        "Nie masz jeszcze kanału $chName na swoim urządzeniu. Czy chcesz do niego dołączyć?"
                    } else {
                        "You haven't joined $chName yet. Do you want to join?"
                    },
                    color = c.textPrimary
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        joinChannelPromptName = null
                        scope.launch {
                            val secret = com.cairn.meshcore.protocol.MeshCoreProtocolHelper.hashtagChannelKey(chName)
                            if (app.sessionManager.joinChannel(chName, secret)) {
                                val joined = app.database.channelDao().observeAll(activeProfileId).first().firstOrNull {
                                    val n = if (it.name.startsWith("#")) it.name else "#${it.name}"
                                    n.equals(chName, ignoreCase = true)
                                }
                                if (joined != null) {
                                    activeConversationKey = "ch:${joined.index}"
                                    selectedTab = CairnTab.CHATS
                                }
                            }
                        }
                    }
                ) {
                    androidx.compose.material3.Text(if (isPolish) "Dołącz" else "Join", color = c.tabChats)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { joinChannelPromptName = null }) {
                    androidx.compose.material3.Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
                }
            }
        )
    }
}
