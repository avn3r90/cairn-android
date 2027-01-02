package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.BatterySampleEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.components.CairnIcons
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HomeHudLayout(
    session: RadioSessionState,
    contacts: List<ContactEntity>,
    recentPackets: List<PacketLogEntity>,
    mentionsToMe: List<MessageEntity>,
    mentionsUnreadCount: Int,
    selfNick: String,
    inRadioCount: Int,
    localOnlyCount: Int,
    maxContacts: Int?,
    showPin: Boolean,
    onTogglePin: () -> Unit,
    nodeFilterState: NodeFilterState,
    onCycleAdvertSort: () -> Unit,
    isPolish: Boolean,
    onOpenConnect: () -> Unit,
    onOpenQuickPanel: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenGpsFix: () -> Unit,
    onOpenMentions: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenSpectrum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Hero Radio & Connection Instrument Card
        CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenQuickPanel) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(CairnIcons.Radio, null, tint = c.tabRadio, modifier = Modifier.size(14.dp))
                        Text(text = s.cardRadio, style = t.labelCaps, color = c.textSecondary)
                    }
                    Spacer(Modifier.height(2.dp))
                    val freq = session.selfInfo?.let { "${"%.3f".format(it.freqMHz)} MHz" } ?: "---.--- MHz"
                    Text(text = freq, style = t.metricLarge, color = c.textPrimary)
                }
                MiniSpectrumBars(
                    recentContacts = contacts,
                    fallbackColor = c.textDim,
                    warnColor = c.warn,
                    chatColor = c.tabChats,
                    nodeColor = c.tabNodes,
                    okColor = c.ok,
                    modifier = Modifier.padding(top = 4.dp).width(92.dp).height(26.dp)
                )
            }
            val radioLine = session.selfInfo?.let {
                "${it.txPowerDbm} dBm · SF${it.sf} · CR${it.cr}"
            } ?: s.noData
            val rfStats = session.radioStats?.let {
                " · RSSI ${it.lastRssiDbm} · SNR ${"%.1f".format(it.lastSnrDb)}"
            } ?: ""
            Text(
                text = radioLine + rfStats,
                style = t.monoData,
                color = c.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CairnRadii.xs))
                    .background(c.surfaceAlt)
                    .clickable { onOpenConnect() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val deviceLabel = session.selfInfo?.nodeName?.ifBlank { null } ?: session.transportType?.name ?: "---"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (session.isConnected) c.ok else c.danger)
                    )
                    Text(
                        text = if (session.isConnected) "${s.connected}: $deviceLabel" else s.disconnected,
                        style = t.bodySmall,
                        color = if (session.isConnected) c.textPrimary else c.danger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val pin = session.deviceInfo?.blePin
                if (pin != null && pin > 0) {
                    val pinText = if (showPin) "%06d".format(pin) else "******"
                    Text(
                        text = "PIN $pinText",
                        style = t.monoData,
                        color = c.accent,
                        modifier = Modifier.clickable { onTogglePin() }
                    )
                }
            }
        }

        // 2. Compact 3-pill telemetry row (Battery, Nodes, GPS Fix)
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CairnCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenBatterySettings
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(CairnIcons.Power, null, tint = c.ok, modifier = Modifier.size(14.dp))
                    Text(text = s.cardBattery, style = t.labelCaps, color = c.textSecondary, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = session.batteryPercent?.let { "$it%" } ?: "--%",
                    style = t.titlePage,
                    color = c.textPrimary
                )
                Text(
                    text = session.battery?.let { "${"%.2f".format(it.batteryVolts)} V" } ?: s.noData,
                    style = t.monoData,
                    color = c.textSecondary,
                    maxLines = 1
                )
            }

            CairnCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenNodes
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(CairnIcons.Nodes, null, tint = c.tabNodes, modifier = Modifier.size(14.dp))
                        Text(text = s.cardNodes, style = t.labelCaps, color = c.textSecondary, maxLines = 1)
                    }
                    if (session.newAdvertCount > 0) {
                        Text(text = "+${session.newAdvertCount}", style = t.monoData, color = c.magenta)
                    }
                }
                Spacer(Modifier.height(4.dp))
                val maxPart = maxContacts?.let { "/$it" } ?: ""
                Text(
                    text = "$inRadioCount$maxPart",
                    style = t.titlePage,
                    color = c.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = if (localOnlyCount > 0) {
                        if (isPolish) "+$localOnlyCount lok." else "+$localOnlyCount loc."
                    } else {
                        if (isPolish) "pamięć radia" else "radio memory"
                    },
                    style = t.monoData,
                    color = if (localOnlyCount > 0) c.accent else c.textSecondary,
                    maxLines = 1
                )
            }

            CairnCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenGpsFix
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(CairnIcons.MapGps, null, tint = c.tabMap, modifier = Modifier.size(14.dp))
                    Text(text = s.cardGps, style = t.labelCaps, color = c.textSecondary, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                val lat = session.selfInfo?.latitude
                val lon = session.selfInfo?.longitude
                val hasPos = lat != null && lon != null && (lat != 0.0 || lon != 0.0)
                Text(
                    text = if (hasPos) "Fix" else if (isPolish) "Brak" else "No fix",
                    style = t.titlePage,
                    color = if (hasPos) c.ok else c.textDim
                )
                Text(
                    text = if (hasPos) "${"%.4f".format(lat)}° N" else "---",
                    style = t.monoData,
                    color = c.textSecondary,
                    maxLines = 1
                )
            }
        }

        // 3. Mentions card
        HomeMentionsCard(
            mentionsToMe = mentionsToMe,
            mentionsUnreadCount = mentionsUnreadCount,
            selfNick = selfNick,
            isPolish = isPolish,
            onClick = onOpenMentions
        )

        // 4. Compact Live Traffic strip
        val latest = recentPackets.firstOrNull()
        CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenSpectrum) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = s.cardTraffic, style = t.labelCaps, color = c.warn)
                Text(text = "${recentPackets.size} pkt", style = t.monoData, color = c.accent)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (latest == null) {
                    s.noData
                } else {
                    "${latest.summary} · ${latest.hopCount} skoków · RSSI ${latest.rssiDbm} dBm · SNR ${"%.2f".format(latest.snrDb)} dB"
                },
                style = t.monoData,
                color = if (latest == null) c.textDim else c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 5. Recent Adverts filling remaining space
        RecentAdvertsTile(
            contacts = contacts,
            filterState = nodeFilterState,
            onCycleSort = onCycleAdvertSort,
            isPolish = isPolish,
            modifier = Modifier.fillMaxWidth().weight(1f),
            onClick = onOpenNodes
        )
    }
}

@Composable
internal fun HomeBentoLayout(
    session: RadioSessionState,
    contacts: List<ContactEntity>,
    recentPackets: List<PacketLogEntity>,
    batteryHistory: List<BatterySampleEntity>,
    mentionsToMe: List<MessageEntity>,
    mentionsUnreadCount: Int,
    selfNick: String,
    inRadioCount: Int,
    localOnlyCount: Int,
    maxContacts: Int?,
    compCount: Int,
    rptCount: Int,
    roomCount: Int,
    sensCount: Int,
    showPin: Boolean,
    onTogglePin: () -> Unit,
    nodeFilterState: NodeFilterState,
    onCycleAdvertSort: () -> Unit,
    isPolish: Boolean,
    onOpenConnect: () -> Unit,
    onOpenQuickPanel: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenGpsFix: () -> Unit,
    onOpenMentions: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenSpectrum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    var feedTab by remember { mutableIntStateOf(0) } // 0 = Adverts, 1 = Live log

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Asymmetric Bento Top Grid
        Row(
            modifier = Modifier.fillMaxWidth().height(186.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left tall card: Nodes gauge
            CairnCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenNodes
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(CairnIcons.Nodes, null, tint = c.tabNodes, modifier = Modifier.size(15.dp))
                        Text(text = s.cardNodes, style = t.labelCaps, color = c.textSecondary)
                    }
                    if (session.newAdvertCount > 0) {
                        Text(text = "+${session.newAdvertCount}", style = t.monoData, color = c.magenta)
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val fraction = if (maxContacts != null && maxContacts > 0) {
                        (inRadioCount.toFloat() / maxContacts.toFloat()).coerceIn(0f, 1f)
                    } else 0.7f
                    val trackColor = c.border
                    val arcColor = c.accent
                    val warnColor = c.warn
                    Canvas(modifier = Modifier.size(96.dp)) {
                        val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            style = stroke
                        )
                        drawArc(
                            color = if (fraction > 0.92f) warnColor else arcColor,
                            startAngle = 140f,
                            sweepAngle = 260f * fraction,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (maxContacts != null) "$inRadioCount/$maxContacts" else "$inRadioCount",
                            style = t.titleCard,
                            color = c.textPrimary
                        )
                        if (localOnlyCount > 0) {
                            Text(
                                text = if (isPolish) "+$localOnlyCount lok." else "+$localOnlyCount loc.",
                                style = t.monoData.copy(fontSize = 10.sp),
                                color = c.accent
                            )
                        }
                    }
                }
                Text(
                    text = "COMP $compCount · RPT $rptCount · ROOM $roomCount · SENS $sensCount",
                    style = t.monoData.copy(fontSize = 9.5.sp),
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right column: Battery + GPS Fix stacked
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CairnCard(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onClick = onOpenBatterySettings
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(CairnIcons.Power, null, tint = c.ok, modifier = Modifier.size(14.dp))
                        Text(text = s.cardBattery, style = t.labelCaps, color = c.textSecondary)
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = session.batteryPercent?.let { "$it%" } ?: "--%",
                            style = t.titlePage,
                            color = c.textPrimary
                        )
                        Text(
                            text = session.battery?.let { "${"%.2f".format(it.batteryVolts)} V" } ?: s.noData,
                            style = t.monoData,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    BatterySparkline(
                        samples = batteryHistory,
                        lineColor = c.ok,
                        modifier = Modifier.fillMaxWidth().height(16.dp)
                    )
                }

                CairnCard(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onClick = onOpenGpsFix
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(CairnIcons.MapGps, null, tint = c.tabMap, modifier = Modifier.size(14.dp))
                            Text(text = s.cardGps, style = t.labelCaps, color = c.textSecondary)
                        }
                        val lat = session.selfInfo?.latitude
                        val lon = session.selfInfo?.longitude
                        val hasPos = lat != null && lon != null && (lat != 0.0 || lon != 0.0)
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (hasPos) c.ok else c.textDim)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val lat = session.selfInfo?.latitude
                    val lon = session.selfInfo?.longitude
                    val hasPos = lat != null && lon != null && (lat != 0.0 || lon != 0.0)
                    Text(
                        text = if (hasPos) "${"%.4f".format(lat)}° N" else if (isPolish) "Brak" else "No fix",
                        style = t.titleCard,
                        color = if (hasPos) c.textPrimary else c.textDim,
                        maxLines = 1
                    )
                    if (hasPos) {
                        Text(
                            text = "${"%.4f".format(lon)}° E",
                            style = t.monoData,
                            color = c.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Full-width Radio LoRa & Connection bar
        CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenQuickPanel) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.Radio, null, tint = c.tabRadio, modifier = Modifier.size(15.dp))
                    Text(text = s.cardRadio, style = t.labelCaps, color = c.textSecondary)
                }
                val deviceLabel = session.selfInfo?.nodeName?.ifBlank { null } ?: session.transportType?.name ?: "---"
                val pin = session.deviceInfo?.blePin
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (session.isConnected) deviceLabel else s.disconnected,
                        style = t.monoData,
                        color = if (session.isConnected) c.ok else c.danger,
                        modifier = Modifier.clickable { onOpenConnect() }
                    )
                    if (pin != null && pin > 0) {
                        val pinText = if (showPin) "%06d".format(pin) else "******"
                        Text(
                            text = "PIN $pinText",
                            style = t.monoData,
                            color = c.accent,
                            modifier = Modifier.clickable { onTogglePin() }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            val radioText = session.selfInfo?.let {
                "${"%.3f".format(it.freqMHz)} MHz · ${it.txPowerDbm} dBm · SF${it.sf} · CR${it.cr}"
            } ?: s.noData
            val rfText = session.radioStats?.let {
                " · RSSI ${it.lastRssiDbm} · SNR ${"%.1f".format(it.lastSnrDb)}"
            } ?: ""
            Text(
                text = radioText + rfText,
                style = t.monoData,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 3. Mentions strip
        HomeMentionsCard(
            mentionsToMe = mentionsToMe,
            mentionsUnreadCount = mentionsUnreadCount,
            selfNick = selfNick,
            isPolish = isPolish,
            onClick = onOpenMentions
        )

        // 4. Segmented Tab Switch: [ Ostatnie adverty | Log na żywo ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CairnRadii.sm))
                .background(c.surface)
                .border(c.borderWidth, c.border, RoundedCornerShape(CairnRadii.sm))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                0 to (if (isPolish) "Ostatnie adverty (${contacts.size})" else "Recent adverts (${contacts.size})"),
                1 to (if (isPolish) "Log na żywo (${recentPackets.size})" else "Live log (${recentPackets.size})")
            ).forEach { (idx, label) ->
                val active = feedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .background(if (active) c.accentSoft else Color.Transparent)
                        .clickable { feedTab = idx }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = t.bodySmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                        color = if (active) c.accent else c.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if (feedTab == 0) {
            RecentAdvertsTile(
                contacts = contacts,
                filterState = nodeFilterState,
                onCycleSort = onCycleAdvertSort,
                isPolish = isPolish,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onClick = onOpenNodes
            )
        } else {
            LivePacketsFeedCard(
                packets = recentPackets,
                isPolish = isPolish,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onHeaderClick = onOpenSpectrum
            )
        }
    }
}

@Composable
internal fun HomeFeedLayout(
    session: RadioSessionState,
    contacts: List<ContactEntity>,
    recentPackets: List<PacketLogEntity>,
    mentionsToMe: List<MessageEntity>,
    mentionsUnreadCount: Int,
    selfNick: String,
    inRadioCount: Int,
    localOnlyCount: Int,
    maxContacts: Int?,
    showPin: Boolean,
    onTogglePin: () -> Unit,
    nodeFilterState: NodeFilterState,
    onCycleAdvertSort: () -> Unit,
    isPolish: Boolean,
    onOpenConnect: () -> Unit,
    onOpenQuickPanel: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenGpsFix: () -> Unit,
    onOpenMentions: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenSpectrum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Compact top status pills row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val radioChip = session.selfInfo?.let {
                "${"%.3f".format(it.freqMHz)} MHz · SF${it.sf} · CR${it.cr}"
            } ?: "--- MHz"
            StatusChipPill(text = radioChip, color = c.tabRadio, onClick = onOpenQuickPanel)

            val battChip = session.batteryPercent?.let { pct ->
                val v = session.battery?.let { " · ${"%.2f".format(it.batteryVolts)}V" } ?: ""
                "$pct%$v"
            } ?: "--%"
            StatusChipPill(text = battChip, color = c.ok, onClick = onOpenBatterySettings)

            val nodesChip = buildString {
                append(maxContacts?.let { "$inRadioCount/$it" } ?: "$inRadioCount")
                if (localOnlyCount > 0) append(if (isPolish) " +$localOnlyCount lok." else " +$localOnlyCount loc.")
            }
            StatusChipPill(text = nodesChip, color = c.tabNodes, onClick = onOpenNodes)

            val hasPos = session.selfInfo?.let { it.latitude != 0.0 || it.longitude != 0.0 } == true
            StatusChipPill(
                text = if (hasPos) "GPS Fix" else "GPS ---",
                color = if (hasPos) c.tabMap else c.textDim,
                onClick = onOpenGpsFix
            )
        }

        // 2. Connection pill bar
        Surface(
            shape = RoundedCornerShape(CairnRadii.sm),
            color = c.surface,
            border = BorderStroke(c.borderWidth, if (session.isConnected) c.ok.copy(alpha = 0.5f) else c.danger.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(CairnRadii.sm)).clickable { onOpenConnect() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (session.isConnected) c.ok else c.danger)
                    )
                    val dev = session.selfInfo?.nodeName?.ifBlank { null } ?: session.transportType?.name ?: "---"
                    val rssiTxt = session.radioStats?.let { " · RSSI ${it.lastRssiDbm} dBm" } ?: ""
                    Text(
                        text = if (session.isConnected) "${s.connected} · $dev$rssiTxt" else s.disconnected,
                        style = t.monoData,
                        color = if (session.isConnected) c.textPrimary else c.danger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val pin = session.deviceInfo?.blePin
                if (pin != null && pin > 0) {
                    val pinText = if (showPin) "%06d".format(pin) else "******"
                    Text(
                        text = "PIN $pinText",
                        style = t.monoData,
                        color = c.accent,
                        modifier = Modifier.clickable { onTogglePin() }
                    )
                }
            }
        }

        // 3. Mentions card
        HomeMentionsCard(
            mentionsToMe = mentionsToMe,
            mentionsUnreadCount = mentionsUnreadCount,
            selfNick = selfNick,
            isPolish = isPolish,
            onClick = onOpenMentions
        )

        // 4. Dominant combined Live Mesh Stream (Packets + Adverts)
        CairnCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPolish) "STRUMIEŃ SIECI (ADVERTY & PAKIETY)" else "MESH STREAM (ADVERTS & PACKETS)",
                    style = t.labelCaps,
                    color = c.accent,
                    modifier = Modifier.clickable { onOpenSpectrum() }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (nodeFilterState.sort) {
                            NodeSort.NEWEST -> if (isPolish) "Czas ↓" else "Recent ↓"
                            NodeSort.OLDEST -> if (isPolish) "Czas ↑" else "Oldest ↑"
                            NodeSort.HOPS_ASC -> if (isPolish) "Hopy ↑" else "Hops ↑"
                            NodeSort.HOPS_DESC -> if (isPolish) "Hopy ↓" else "Hops ↓"
                        },
                        style = t.monoData,
                        color = c.textSecondary,
                        modifier = Modifier.clickable { onCycleAdvertSort() }
                    )
                    Text(
                        text = "Spectrum ›",
                        style = t.monoData,
                        color = c.warn,
                        modifier = Modifier.clickable { onOpenSpectrum() }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val nowSec = System.currentTimeMillis() / 1000L
            val adverts = remember(contacts, nodeFilterState.sort) {
                val sorted = when (nodeFilterState.sort) {
                    NodeSort.NEWEST -> contacts.sortedByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
                    NodeSort.OLDEST -> contacts.sortedBy { GeoHelpers.resolveContactLastSeen(it, nowSec) }
                    NodeSort.HOPS_ASC -> contacts.sortedBy { if (it.outPathLen == 0xFF) Int.MAX_VALUE else it.outPathLen and 0x3F }
                    NodeSort.HOPS_DESC -> contacts.sortedByDescending { if (it.outPathLen == 0xFF) -1 else it.outPathLen and 0x3F }
                }
                sorted.take(24)
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(recentPackets.take(12), key = { "pkt_${it.id}" }) { pkt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSpectrum() }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeFmt.format(Date(pkt.timestampMs)),
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = c.textDim
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "PKT",
                            style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = c.warn
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${pkt.summary} · ${pkt.hopCount}h",
                            style = t.bodySmall,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "SNR ${"%.1f".format(pkt.snrDb)} dB",
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = if (pkt.snrDb >= 0f) c.ok else c.warn
                        )
                    }
                }
                items(adverts, key = { "adv_${it.publicKeyHex}" }) { node ->
                    val type = ContactType.fromCode(node.typeCode)
                    val typeColor = when (type) {
                        ContactType.REPEATER -> c.warn
                        ContactType.ROOM -> c.tabChats
                        ContactType.SENSOR -> c.ok
                        else -> c.tabNodes
                    }
                    val lastSeen = GeoHelpers.resolveContactLastSeen(node, nowSec)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenNodes() }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = type.shortLabel(),
                            style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = typeColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = node.name,
                            style = t.bodySmall,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val hopsLabel = if (node.outPathLen == 0xFF) "Flood" else "${node.outPathLen and 0x3F}h"
                        Text(
                            text = "$hopsLabel · ${GeoHelpers.formatRelativeTime(lastSeen, isPolish)}",
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = c.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMentionsCard(
    mentionsToMe: List<MessageEntity>,
    mentionsUnreadCount: Int,
    selfNick: String,
    isPolish: Boolean,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(CairnIcons.Chat, null, tint = c.tabChats, modifier = Modifier.size(15.dp))
                Text(
                    text = if (isPolish) "WZMIANKI (${mentionsToMe.size})" else "MENTIONS (${mentionsToMe.size})",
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
                        text = "$mentionsUnreadCount",
                        style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = c.onAccent
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        if (mentionsToMe.isEmpty()) {
            Text(
                text = if (isPolish) "Brak wzmianek" else "No mentions",
                style = t.bodySmall,
                color = c.textDim
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                mentionsToMe.take(4).forEach { msg ->
                    val sender = (msg.senderName?.takeIf { it.isNotBlank() } ?: msg.conversationKey.take(6)).take(12)
                    val cleanedBody = remember(msg.text, selfNick) {
                        var txt = msg.text.trim()
                        if (selfNick.isNotEmpty()) {
                            txt = txt.replace("@[$selfNick]", "", ignoreCase = true)
                                .replace("@$selfNick", "", ignoreCase = true)
                                .trim()
                        }
                        txt.ifBlank { msg.text.trim() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$sender:",
                            style = t.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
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

@Composable
private fun LivePacketsFeedCard(
    packets: List<PacketLogEntity>,
    isPolish: Boolean,
    modifier: Modifier = Modifier,
    onHeaderClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    CairnCard(modifier = modifier, onClick = onHeaderClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isPolish) "LOG RUCHU · NA ŻYWO" else "LIVE TRAFFIC LOG",
                style = t.labelCaps,
                color = c.warn
            )
            Text(text = "${packets.size} pkt ›", style = t.monoData, color = c.accent)
        }
        Spacer(Modifier.height(6.dp))
        if (packets.isEmpty()) {
            Text(
                text = if (isPolish) "Brak odebranych pakietów" else "No packets yet",
                style = t.bodySmall,
                color = c.textDim
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(packets.take(30), key = { it.id }) { pkt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeFmt.format(Date(pkt.timestampMs)),
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = c.textDim
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${pkt.summary} · ${pkt.hopCount}h",
                            style = t.bodySmall,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "RSSI ${pkt.rssiDbm} · SNR ${"%.1f".format(pkt.snrDb)}",
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = if (pkt.snrDb >= 0f) c.ok else c.warn
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChipPill(
    text: String,
    color: Color,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    Surface(
        shape = RoundedCornerShape(CairnRadii.pill),
        color = c.surface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = Modifier.clip(RoundedCornerShape(CairnRadii.pill)).clickable { onClick() }
    ) {
        Text(
            text = text,
            style = t.monoData.copy(fontSize = 11.sp),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MiniSpectrumBars(
    recentContacts: List<ContactEntity>,
    fallbackColor: Color,
    warnColor: Color,
    chatColor: Color,
    nodeColor: Color,
    okColor: Color,
    modifier: Modifier = Modifier
) {
    val nowSec = System.currentTimeMillis() / 1000L
    val barsData = remember(recentContacts) {
        recentContacts
            .sortedByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
            .take(20)
            .reversed()
    }
    Canvas(modifier = modifier) {
        val bars = 20
        val barW = size.width / (bars * 1.6f)
        val gap = barW * 0.6f
        for (i in 0 until bars) {
            val node = barsData.getOrNull(i)
            val frac = if (node == null) {
                0.28f
            } else if (node.outPathLen == 0xFF) {
                0.48f
            } else {
                when (node.outPathLen and 0x3F) {
                    0 -> 1.0f
                    1 -> 0.85f
                    2 -> 0.70f
                    3 -> 0.55f
                    else -> 0.40f
                }
            }
            val barColor = if (node == null) {
                fallbackColor.copy(alpha = 0.35f)
            } else {
                when (ContactType.fromCode(node.typeCode)) {
                    ContactType.REPEATER -> warnColor
                    ContactType.ROOM -> chatColor
                    ContactType.SENSOR -> okColor
                    else -> nodeColor
                }
            }
            val h = size.height * frac
            val x = i * (barW + gap)
            drawRoundRect(
                color = barColor,
                topLeft = androidx.compose.ui.geometry.Offset(x, size.height - h),
                size = androidx.compose.ui.geometry.Size(barW, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
