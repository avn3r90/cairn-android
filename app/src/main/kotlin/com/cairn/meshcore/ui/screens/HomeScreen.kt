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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
    val columns = if (isWideScreen) 3 else 2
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

    val density = LocalDensity.current
    val gridState = rememberLazyGridState()
    var containerBottomPx by remember { mutableFloatStateOf(0f) }
    var trafficBottomPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .onGloballyPositioned { coords ->
                val b = coords.positionInRoot().y + coords.size.height
                if (abs(b - containerBottomPx) > 1f) containerBottomPx = b
            }
    ) {
        val fallbackHeight = (maxHeight - if (isWideScreen) 370.dp else 486.dp).coerceAtLeast(136.dp)
        val advertsHeight = if (containerBottomPx > 0f && trafficBottomPx > 0f) {
            val spacingPx = with(density) { (8.dp + 10.dp).toPx() }
            val remDp = with(density) { (containerBottomPx - trafficBottomPx - spacingPx).toDp() }
            remDp.coerceAtLeast(136.dp)
        } else {
            fallbackHeight
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        // Telemetry strip & connect prompt
        item(span = { GridItemSpan(columns) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Telemetry strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .background(c.surface)
                        .border(c.borderWidth, c.border, RoundedCornerShape(CairnRadii.sm))
                        .clickable { onOpenQuickPanel() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val freqTxt = session.selfInfo?.let { "${"%.3f".format(it.freqMHz)} MHz" } ?: "--- MHz"
                    val sfTxt = session.selfInfo?.let { "SF${it.sf} BW${it.bwKHz.toInt()}" } ?: "SF-- BW--"
                    val nfTxt = session.radioStats?.let { "NF ${it.noiseFloorDbm} dBm" } ?: "NF --"
                    Text(text = freqTxt, style = t.monoData, color = c.warn)
                    Text(text = sfTxt, style = t.monoData, color = c.textSecondary)
                    Text(text = nfTxt, style = t.monoData, color = c.accent)
                }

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
            }
        }

        // 1. Battery
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = onOpenBatterySettings
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.Power, null, tint = c.ok, modifier = Modifier.size(16.dp))
                    Text(text = s.cardBattery, style = t.labelCaps, color = c.textSecondary)
                }
                Spacer(Modifier.height(2.dp))
                val pctStr = session.batteryPercent?.let { "$it%" } ?: "--%"
                val mvStr = session.battery?.let { "${"%.2f".format(it.batteryVolts)} V" } ?: s.noData
                Text(text = pctStr, style = t.metricLarge, color = c.textPrimary)
                Text(text = mvStr, style = t.monoData, color = c.textSecondary)
                Spacer(Modifier.weight(1f))
                BatterySparkline(
                    samples = batteryHistory,
                    lineColor = c.ok,
                    modifier = Modifier.fillMaxWidth().height(16.dp)
                )
            }
        }

        // 2. Mentions (up to 5 latest messages directed to me)
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = {
                    if (mentionsToMe.isNotEmpty()) {
                        showMentionsDialog = true
                    } else {
                        onNavigateTab(CairnTab.CHATS)
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(CairnIcons.Chat, null, tint = c.tabChats, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isPolish) "WZMIANKI" else "MENTIONS",
                            style = t.labelCaps,
                            color = c.textSecondary
                        )
                    }
                    if (mentionsUnreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.pill))
                                .background(c.ok)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = mentionsUnreadCount.toString(),
                                style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.onAccent
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                if (mentionsToMe.isEmpty()) {
                    Text(
                        text = if (isPolish) "Brak wzmianek" else "No mentions",
                        style = t.bodySmall,
                        color = c.textDim
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        mentionsToMe.take(4).forEach { msg ->
                            val rawSender = msg.senderName?.takeIf { it.isNotBlank() } ?: msg.conversationKey.take(6)
                            val shortSender = if (rawSender.length > 9) rawSender.take(8) + "…" else rawSender
                            val cleanedBody = remember(msg.text, selfNick) {
                                var txt = msg.text.trim()
                                if (selfNick.isNotEmpty()) {
                                    txt = txt.replace("@[$selfNick]", "", ignoreCase = true)
                                        .replace("@$selfNick", "", ignoreCase = true)
                                        .trimStart(' ', ':', ',', '-', '>')
                                }
                                txt.ifEmpty { msg.text.trim() }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$shortSender:",
                                    style = t.bodySmall.copy(
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (!msg.isRead) c.accent else c.tabChats,
                                    maxLines = 1
                                )
                                Text(
                                    text = cleanedBody,
                                    style = t.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                    color = if (!msg.isRead) c.accent else c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Nodes
        item {
            val compCount = remember(contacts) {
                contacts.count {
                    val tp = ContactType.fromCode(it.typeCode)
                    tp != ContactType.REPEATER && tp != ContactType.ROOM && tp != ContactType.SENSOR
                }
            }
            val rptCount = remember(contacts) {
                contacts.count { ContactType.fromCode(it.typeCode) == ContactType.REPEATER }
            }
            val roomCount = remember(contacts) {
                contacts.count { ContactType.fromCode(it.typeCode) == ContactType.ROOM }
            }
            val sensCount = remember(contacts) {
                contacts.count { ContactType.fromCode(it.typeCode) == ContactType.SENSOR }
            }
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = { onNavigateTab(CairnTab.NODES) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(CairnIcons.Nodes, null, tint = c.tabNodes, modifier = Modifier.size(16.dp))
                        Text(text = s.cardNodes, style = t.labelCaps, color = c.textSecondary)
                    }
                    if (session.newAdvertCount > 0) {
                        Text(text = "+${session.newAdvertCount}", style = t.monoData, color = c.magenta)
                    }
                }
                Spacer(Modifier.height(4.dp))
                val maxContacts = session.deviceInfo?.maxContacts?.takeIf { it > 0 }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = contacts.size.toString(), style = t.metricLarge, color = c.textPrimary)
                    if (maxContacts != null) {
                        Text(
                            text = "/$maxContacts",
                            style = t.monoData.copy(fontSize = 11.sp),
                            color = c.textDim,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                val statStyle = t.monoData.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COMP $compCount",
                        style = statStyle,
                        color = c.tabNodes,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "RPT $rptCount",
                        style = statStyle,
                        color = c.warn,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROOM $roomCount",
                        style = statStyle,
                        color = c.tabChats,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "SENS $sensCount",
                        style = statStyle,
                        color = c.ok,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Radio LoRa
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = onOpenQuickPanel
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.Radio, null, tint = c.tabRadio, modifier = Modifier.size(16.dp))
                    Text(text = s.cardRadio, style = t.labelCaps, color = c.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
                val freq = session.selfInfo?.let { "${"%.3f".format(it.freqMHz)}" } ?: "---.---"
                Text(text = freq, style = t.metricLarge, color = c.textPrimary)
                val radioLine = session.selfInfo?.let { "${it.txPowerDbm} dBm · SF${it.sf}" } ?: s.noData
                val snrLine = session.radioStats?.let { "RSSI ${it.lastRssiDbm} · SNR ${"%.1f".format(it.lastSnrDb)}" } ?: ""
                Text(text = radioLine, style = t.monoData, color = c.textSecondary)
                if (snrLine.isNotEmpty()) {
                    Text(text = snrLine, style = t.monoData, color = c.accent)
                }
            }
        }

        // 5. GPS Fix
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = { showGpsFixDialog = true }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.MapGps, null, tint = c.tabMap, modifier = Modifier.size(16.dp))
                    Text(text = s.cardGps, style = t.labelCaps, color = c.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
                val lat = session.selfInfo?.latitude
                val lon = session.selfInfo?.longitude
                val hasPos = lat != null && lon != null && (lat != 0.0 || lon != 0.0)
                Text(
                    text = if (hasPos) "GPS Fix" else "--",
                    style = t.metricLarge,
                    color = if (hasPos) c.ok else c.textDim
                )
                if (hasPos) {
                    Text(text = "${"%.4f".format(lat)}° N", style = t.monoData, color = c.textSecondary)
                    Text(text = "${"%.4f".format(lon)}° E", style = t.monoData, color = c.textSecondary)
                } else {
                    Text(text = s.noData, style = t.bodySmall, color = c.textDim)
                }
            }
        }

        // 6. Connection
        item {
            val pin = session.deviceInfo?.blePin?.takeIf { it > 0 }
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(108.dp),
                onClick = {
                    if (pin != null) showPin = !showPin else onOpenConnect()
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(CairnIcons.Wifi, null, tint = c.accent, modifier = Modifier.size(16.dp))
                        Text(text = s.cardConnection, style = t.labelCaps, color = c.textSecondary)
                    }
                    Text(
                        text = "›",
                        style = t.titleCard,
                        color = c.accent,
                        modifier = Modifier.clickable { onOpenConnect() }.padding(horizontal = 4.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                val statusLabel = if (session.isConnected) s.connected else s.disconnected
                Text(
                    text = statusLabel,
                    style = t.titleCard,
                    color = if (session.isConnected) c.ok else c.textSecondary
                )
                Text(
                    text = session.deviceInfo?.manufacturerName?.ifBlank { session.transportType?.name ?: "" }
                        ?: (session.transportType?.name ?: "BLE / USB / TCP"),
                    style = t.bodySmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (pin != null) {
                    Text(
                        text = if (showPin) "PIN: $pin" else "PIN: ******",
                        style = t.monoData,
                        color = c.accent
                    )
                }
            }
        }

        // 7. Live Traffic Log
        item(span = { GridItemSpan(columns) }) {
            val latest = recentPackets.firstOrNull()
            CairnCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
                            val b = coords.positionInRoot().y + coords.size.height
                            if (abs(b - trafficBottomPx) > 1f) trafficBottomPx = b
                        }
                    },
                onClick = { onNavigateTab(CairnTab.NODES) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = s.cardTraffic, style = t.labelCaps, color = c.warn)
                    Text(
                        text = "${recentPackets.size} pkt",
                        style = t.monoData,
                        color = c.accent
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (latest == null) {
                    Text(text = s.noData, style = t.bodySmall, color = c.textDim)
                } else {
                    Text(
                        text = "${latest.summary} · ${latest.hopCount} skoków · RSSI ${latest.rssiDbm} dBm · SNR ${"%.2f".format(latest.snrDb)} dB",
                        style = t.monoData,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 8. Recent Adverts (ADV) adaptive bottom tile filling down to bottom nav bar
        item(span = { GridItemSpan(columns) }) {
            RecentAdvertsTile(
                contacts = contacts,
                filterState = nodeFilterState,
                onCycleSort = {
                    val values = NodeSort.entries
                    val next = values[(nodeFilterState.sort.ordinal + 1) % values.size]
                    onUpdateNodeFilter(nodeFilterState.copy(sort = next))
                },
                isPolish = s.cardChats == "CZATY",
                modifier = Modifier.fillMaxWidth().height(advertsHeight),
                onClick = { onNavigateTab(CairnTab.NODES) }
            )
        }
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
private fun RecentAdvertsTile(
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
private fun BatterySparkline(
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
