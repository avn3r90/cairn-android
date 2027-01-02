package com.cairn.meshcore.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.BatterySampleEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.components.CairnIcons
import com.cairn.meshcore.ui.components.CairnTab
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    isWideScreen: Boolean,
    layoutStyle: com.cairn.meshcore.ui.theme.HomeLayoutStyle = com.cairn.meshcore.ui.theme.HomeLayoutStyle.HUD,
    session: RadioSessionState,
    contacts: List<ContactEntity>,
    recentMessages: List<MessageEntity>,
    unreadCount: Int,
    recentPackets: List<PacketLogEntity>,
    batteryHistory: List<BatterySampleEntity>,
    nodeFilterState: NodeFilterState = NodeFilterState(),
    onUpdateNodeFilter: (NodeFilterState) -> Unit = {},
    onNavigateTab: (CairnTab) -> Unit,
    onOpenConnect: () -> Unit,
    onOpenQuickPanel: () -> Unit,
    onOpenSpectrum: () -> Unit = {},
    onOpenSelfOnMap: () -> Unit = { onNavigateTab(CairnTab.MAP) },
    onOpenMentionMessage: (MessageEntity) -> Unit = { onNavigateTab(CairnTab.CHATS) },
    onOpenBatterySettings: () -> Unit = onOpenQuickPanel,
    onSaveGpsLocation: (lat: Double, lon: Double) -> Unit = { _, _ -> }
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val isPolish = s.cardChats == "CZATY"
    var showPin by remember { mutableStateOf(false) }
    var showMentionsDialog by remember { mutableStateOf(false) }
    var showGpsFixDialog by remember { mutableStateOf(false) }
    val selfNick = session.selfInfo?.nodeName?.trim().orEmpty()
    val mentionsToMe = remember(recentMessages, selfNick) {
        recentMessages
            .filter { msg ->
                !msg.isOutgoing && (
                    !msg.isChannel ||
                        (selfNick.isNotEmpty() && (
                            msg.text.contains("@[$selfNick]", ignoreCase = true) ||
                                msg.text.contains("@$selfNick", ignoreCase = true)
                            ))
                    )
            }
            .sortedByDescending { it.timestampSeconds }
            .take(5)
    }
    val mentionsUnreadCount = remember(mentionsToMe) { mentionsToMe.count { !it.isRead } }

    val inRadioCount = remember(contacts) { contacts.count { !it.isLocalOnly } }
    val localOnlyCount = remember(contacts) { contacts.count { it.isLocalOnly } }
    val maxContacts = session.deviceInfo?.maxContacts?.takeIf { it > 0 }
    val compCount = remember(contacts) {
        contacts.count {
            val tp = ContactType.fromCode(it.typeCode)
            tp != ContactType.REPEATER && tp != ContactType.ROOM && tp != ContactType.SENSOR
        }
    }
    val rptCount = remember(contacts) { contacts.count { ContactType.fromCode(it.typeCode) == ContactType.REPEATER } }
    val roomCount = remember(contacts) { contacts.count { ContactType.fromCode(it.typeCode) == ContactType.ROOM } }
    val sensCount = remember(contacts) { contacts.count { ContactType.fromCode(it.typeCode) == ContactType.SENSOR } }

    val onCycleAdvertSort: () -> Unit = {
        val values = NodeSort.entries
        val next = values[(nodeFilterState.sort.ordinal + 1) % values.size]
        onUpdateNodeFilter(nodeFilterState.copy(sort = next))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!session.isConnected) {
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                isActive = true,
                accentOverride = c.accent,
                onClick = onOpenConnect
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = s.connectAction, style = t.titleCard, color = c.accent)
                        Text(text = s.connectRadioPrompt, style = t.bodySmall, color = c.textSecondary)
                    }
                    Text(text = "›", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.accent)
                }
            }
        }

        when (layoutStyle) {
            com.cairn.meshcore.ui.theme.HomeLayoutStyle.HUD -> HomeHudLayout(
                session = session,
                contacts = contacts,
                recentPackets = recentPackets,
                mentionsToMe = mentionsToMe,
                mentionsUnreadCount = mentionsUnreadCount,
                selfNick = selfNick,
                inRadioCount = inRadioCount,
                localOnlyCount = localOnlyCount,
                maxContacts = maxContacts,
                showPin = showPin,
                onTogglePin = { showPin = !showPin },
                nodeFilterState = nodeFilterState,
                onCycleAdvertSort = onCycleAdvertSort,
                isPolish = isPolish,
                onOpenConnect = onOpenConnect,
                onOpenQuickPanel = onOpenQuickPanel,
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenGpsFix = { showGpsFixDialog = true },
                onOpenMentions = {
                    if (mentionsToMe.isNotEmpty()) showMentionsDialog = true else onNavigateTab(CairnTab.CHATS)
                },
                onOpenNodes = { onNavigateTab(CairnTab.NODES) },
                onOpenSpectrum = onOpenSpectrum,
                modifier = Modifier.weight(1f)
            )
            com.cairn.meshcore.ui.theme.HomeLayoutStyle.BENTO -> HomeBentoLayout(
                session = session,
                contacts = contacts,
                recentPackets = recentPackets,
                batteryHistory = batteryHistory,
                mentionsToMe = mentionsToMe,
                mentionsUnreadCount = mentionsUnreadCount,
                selfNick = selfNick,
                inRadioCount = inRadioCount,
                localOnlyCount = localOnlyCount,
                maxContacts = maxContacts,
                compCount = compCount,
                rptCount = rptCount,
                roomCount = roomCount,
                sensCount = sensCount,
                showPin = showPin,
                onTogglePin = { showPin = !showPin },
                nodeFilterState = nodeFilterState,
                onCycleAdvertSort = onCycleAdvertSort,
                isPolish = isPolish,
                onOpenConnect = onOpenConnect,
                onOpenQuickPanel = onOpenQuickPanel,
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenGpsFix = { showGpsFixDialog = true },
                onOpenMentions = {
                    if (mentionsToMe.isNotEmpty()) showMentionsDialog = true else onNavigateTab(CairnTab.CHATS)
                },
                onOpenNodes = { onNavigateTab(CairnTab.NODES) },
                onOpenSpectrum = onOpenSpectrum,
                modifier = Modifier.weight(1f)
            )
            com.cairn.meshcore.ui.theme.HomeLayoutStyle.FEED -> HomeFeedLayout(
                session = session,
                contacts = contacts,
                recentPackets = recentPackets,
                mentionsToMe = mentionsToMe,
                mentionsUnreadCount = mentionsUnreadCount,
                selfNick = selfNick,
                inRadioCount = inRadioCount,
                localOnlyCount = localOnlyCount,
                maxContacts = maxContacts,
                showPin = showPin,
                onTogglePin = { showPin = !showPin },
                nodeFilterState = nodeFilterState,
                onCycleAdvertSort = onCycleAdvertSort,
                isPolish = isPolish,
                onOpenConnect = onOpenConnect,
                onOpenQuickPanel = onOpenQuickPanel,
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenGpsFix = { showGpsFixDialog = true },
                onOpenMentions = {
                    if (mentionsToMe.isNotEmpty()) showMentionsDialog = true else onNavigateTab(CairnTab.CHATS)
                },
                onOpenNodes = { onNavigateTab(CairnTab.NODES) },
                onOpenSpectrum = onOpenSpectrum,
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (showMentionsDialog) {
        val timeFmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showMentionsDialog = false },
            containerColor = c.surface,
            title = {
                Text(
                    text = if (isPolish) "Ostatnie wzmianki (${mentionsToMe.size})" else "Recent mentions (${mentionsToMe.size})",
                    style = t.titleCard,
                    color = c.tabChats
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mentionsToMe.forEach { msg ->
                        val sender = msg.senderName?.takeIf { it.isNotBlank() } ?: msg.conversationKey.take(8)
                        val place = if (msg.isChannel) {
                            "#${msg.conversationKey.removePrefix("ch:")}"
                        } else {
                            if (isPolish) "PW" else "DM"
                        }
                        val hhmm = timeFmt.format(java.util.Date(msg.timestampSeconds * 1000L))
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = if (!msg.isRead) c.accentSoft else c.surfaceAlt,
                            border = BorderStroke(1.dp, if (!msg.isRead) c.accent else c.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showMentionsDialog = false
                                    onOpenMentionMessage(msg)
                                }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$sender · $place",
                                        style = t.monoData.copy(fontWeight = FontWeight.Bold),
                                        color = if (!msg.isRead) c.accent else c.textPrimary
                                    )
                                    Text(text = hhmm, style = t.monoData, color = c.textSecondary)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = msg.text,
                                    style = t.bodySmall,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showMentionsDialog = false
                        onNavigateTab(CairnTab.CHATS)
                    }
                ) {
                    Text(if (isPolish) "Wszystkie czaty" else "All chats", color = c.accent)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showMentionsDialog = false }) {
                    Text(if (isPolish) "Zamknij" else "Close", color = c.textSecondary)
                }
            }
        )
    }

    if (showGpsFixDialog) {
        GpsFixDialog(
            initialLat = session.selfInfo?.latitude?.takeIf { it != 0.0 },
            initialLon = session.selfInfo?.longitude?.takeIf { it != 0.0 },
            isConnected = session.isConnected,
            isPolish = isPolish,
            onSave = { lat, lon ->
                onSaveGpsLocation(lat, lon)
                showGpsFixDialog = false
            },
            onOpenMap = {
                showGpsFixDialog = false
                onOpenSelfOnMap()
            },
            onDismiss = { showGpsFixDialog = false }
        )
    }
}

@Composable
private fun GpsFixDialog(
    initialLat: Double?,
    initialLon: Double?,
    isConnected: Boolean,
    isPolish: Boolean,
    onSave: (Double, Double) -> Unit,
    onOpenMap: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var addressQuery by remember { mutableStateOf("") }
    var latStr by remember { mutableStateOf(initialLat?.let { "%.6f".format(Locale.US, it) } ?: "") }
    var lonStr by remember { mutableStateOf(initialLon?.let { "%.6f".format(Locale.US, it) } ?: "") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val pos = GeoHelpers.readLastKnownPhoneGps(context)
            if (pos != null) {
                latStr = "%.6f".format(Locale.US, pos.first)
                lonStr = "%.6f".format(Locale.US, pos.second)
                statusMsg = if (isPolish) "Pobrano z GPS telefonu" else "Loaded from phone GPS"
                statusIsError = false
            } else {
                statusMsg = if (isPolish) "Brak aktualnego odczytu GPS" else "No phone GPS fix available"
                statusIsError = true
            }
        } else {
            statusMsg = if (isPolish) "Brak uprawnień lokalizacji" else "Location permission denied"
            statusIsError = true
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary
    )

    val parsedLat = latStr.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val parsedLon = lonStr.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Lokalizacja GPS Fix" else "GPS Fix Location",
                style = t.titleCard,
                color = c.tabMap
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = addressQuery,
                        onValueChange = { addressQuery = it },
                        label = { Text(if (isPolish) "Adres lub miejscowość" else "Address or city", style = t.bodySmall) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (addressQuery.isBlank() || isSearching) return@Button
                            isSearching = true
                            statusMsg = if (isPolish) "Szukanie adresu…" else "Searching address…"
                            statusIsError = false
                            scope.launch {
                                val res = GeoHelpers.geocodeAddress(context, addressQuery)
                                isSearching = false
                                if (res != null) {
                                    latStr = "%.6f".format(Locale.US, res.first)
                                    lonStr = "%.6f".format(Locale.US, res.second)
                                    statusMsg = if (isPolish) "Znaleziono współrzędne" else "Coordinates found"
                                    statusIsError = false
                                } else {
                                    statusMsg = if (isPolish) "Nie znaleziono adresu" else "Address not found"
                                    statusIsError = true
                                }
                            }
                        },
                        enabled = addressQuery.isNotBlank() && !isSearching,
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Szukaj" else "Find", style = t.bodySmall)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latStr,
                        onValueChange = { latStr = it },
                        label = { Text("Lat", style = t.bodySmall) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lonStr,
                        onValueChange = { lonStr = it },
                        label = { Text("Lon", style = t.bodySmall) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                val pos = GeoHelpers.readLastKnownPhoneGps(context)
                                if (pos != null) {
                                    latStr = "%.6f".format(Locale.US, pos.first)
                                    lonStr = "%.6f".format(Locale.US, pos.second)
                                    statusMsg = if (isPolish) "Pobrano z GPS telefonu" else "Loaded from phone GPS"
                                    statusIsError = false
                                } else {
                                    statusMsg = if (isPolish) "Brak aktualnego odczytu GPS" else "No phone GPS fix available"
                                    statusIsError = true
                                }
                            } else {
                                locPermLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.tabMap),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Text(if (isPolish) "GPS telefonu" else "Phone GPS", style = t.bodySmall)
                    }
                    Button(
                        onClick = onOpenMap,
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Text(if (isPolish) "Pokaż na mapie" else "Show on map", style = t.bodySmall)
                    }
                }

                statusMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = t.bodySmall,
                        color = if (statusIsError) c.danger else c.ok
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isConnected && parsedLat != null && parsedLon != null,
                onClick = {
                    if (parsedLat != null && parsedLon != null) {
                        onSave(parsedLat, parsedLon)
                    }
                }
            ) {
                Text(
                    text = if (isPolish) "Zapisz" else "Save",
                    color = if (isConnected && parsedLat != null && parsedLon != null) c.tabMap else c.textDim
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Zamknij" else "Close", color = c.textSecondary)
            }
        }
    )
}

@Composable
internal fun RecentAdvertsTile(
    contacts: List<ContactEntity>,
    filterState: NodeFilterState,
    onCycleSort: () -> Unit,
    isPolish: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }
    val filteredAll = remember(contacts, filterState, nowSec) {
        filterAndSortNodes(
            contacts = contacts,
            state = filterState,
            onlyWithTimestamp = true,
            nowSec = nowSec
        )
    }

    val sortLabel = when (filterState.sort) {
        NodeSort.NEWEST -> if (isPolish) "Czas ↓" else "Time ↓"
        NodeSort.OLDEST -> if (isPolish) "Czas ↑" else "Time ↑"
        NodeSort.HOPS_ASC -> if (isPolish) "Skoki ↑" else "Hops ↑"
        NodeSort.HOPS_DESC -> if (isPolish) "Skoki ↓" else "Hops ↓"
    }
    val filterBadges = buildList {
        when (filterState.typeFilter) {
            NodeFilter.FAVORITES -> add("★")
            NodeFilter.CHAT -> add("COMP")
            NodeFilter.REPEATER -> add("RPT")
            NodeFilter.ROOM -> add("ROOM")
            NodeFilter.SENSOR -> add("SENS")
            NodeFilter.ALL -> Unit
        }
        when (filterState.hopFilter) {
            HopFilter.ZERO_HOP -> add("0h")
            HopFilter.ONE_TWO -> add("1-2h")
            HopFilter.THREE_PLUS -> add("3+h")
            HopFilter.FLOOD -> add("Flood")
            HopFilter.ALL -> Unit
        }
        when (filterState.timeFilter) {
            TimeWindowFilter.ONE_HOUR -> add("1h")
            TimeWindowFilter.TWENTY_FOUR_HOURS -> add("24h")
            TimeWindowFilter.ALL -> Unit
        }
        if (filterState.onlyWithGps) add("GPS")
    }

    CairnCard(
        modifier = modifier,
        accentOverride = c.tabNodes,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (isPolish) "OSTATNIE ADVERTY" else "RECENT ADVERTS",
                    style = t.labelCaps,
                    color = c.tabNodes,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (filterBadges.isNotEmpty()) {
                    Text(
                        text = filterBadges.joinToString("·"),
                        style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = c.warn,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(CairnRadii.xs),
                    color = if (filterState.sort != NodeSort.NEWEST) c.accentSoft else c.surfaceAlt,
                    border = BorderStroke(
                        1.dp,
                        if (filterState.sort != NodeSort.NEWEST) c.accent else c.border
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .clickable(onClick = onCycleSort)
                ) {
                    Text(
                        text = sortLabel,
                        style = t.monoData.copy(fontSize = 10.sp),
                        color = if (filterState.sort != NodeSort.NEWEST) c.accent else c.textPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = if (filterState.hasActiveFilters) {
                        "${filteredAll.size}/${contacts.size}"
                    } else {
                        "${contacts.size}"
                    },
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (filteredAll.isEmpty()) {
            Text(
                text = if (isPolish) "Brak odebranych advertów" else "No adverts received yet",
                style = t.bodySmall,
                color = c.textDim
            )
        } else {
            val density = LocalDensity.current
            var measuredRowPx by remember { mutableFloatStateOf(0f) }
            val defaultRowPx = with(density) { 17.dp.toPx() }
            val rowSpacingPx = with(density) { 4.dp.toPx() }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val availPx = with(density) { maxHeight.toPx() }
                val effectiveRowPx = if (measuredRowPx > 0f) measuredRowPx else defaultRowPx
                val fitCount = ((availPx + rowSpacingPx) / (effectiveRowPx + rowSpacingPx))
                    .toInt()
                    .coerceAtLeast(1)
                val recent = remember(filteredAll, fitCount) { filteredAll.take(fitCount) }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    recent.forEachIndexed { idx, node ->
                        val type = ContactType.fromCode(node.typeCode)
                        val typeColor = when (type) {
                            ContactType.REPEATER -> c.warn
                            ContactType.ROOM -> c.tabChats
                            ContactType.SENSOR -> c.ok
                            else -> c.tabNodes
                        }
                        val hops = node.outPathLen and 63
                        val pathStr = when {
                            node.outPathLen == 0xFF -> "Flood"
                            hops == 0 -> "0h"
                            else -> "${hops}h"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (idx == 0) {
                                        Modifier.onGloballyPositioned { coords ->
                                            val h = coords.size.height.toFloat()
                                            if (h > 0f && abs(h - measuredRowPx) > 1f) {
                                                measuredRowPx = h
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = type.shortLabel(),
                                    style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = typeColor
                                )
                                Text(
                                    text = node.name,
                                    style = t.bodySmall,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "$pathStr · ${GeoHelpers.formatContactLastSeen(GeoHelpers.resolveContactLastSeen(node, nowSec), isPolish, nowSec)}",
                                style = t.monoData.copy(fontSize = 10.sp),
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BatterySparkline(
    samples: List<BatterySampleEntity>,
    lineColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.5f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 3f
            )
            return@Canvas
        }
        val ordered = samples.take(30).reversed()
        val path = Path()
        ordered.forEachIndexed { idx, s ->
            val x = (idx.toFloat() / (ordered.size - 1).coerceAtLeast(1)) * size.width
            val yNorm = (s.percent.coerceIn(0, 100)) / 100f
            val y = size.height - (yNorm * size.height * 0.85f) - 2f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
    }
}
