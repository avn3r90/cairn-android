package com.cairn.meshcore.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.data.session.RfPulseType
import com.cairn.meshcore.data.session.ZeroHopDiscoveryEntry
import com.cairn.meshcore.protocol.TransportState
import com.cairn.meshcore.protocol.TransportType
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CairnStatusBar(
    title: String,
    tabColor: Color,
    session: RadioSessionState,
    rfPulseFlow: Flow<RfPulseType> = emptyFlow(),
    canNavigateBack: Boolean = false,
    showAntenna: Boolean = false,
    onAntennaClick: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onBarClick: () -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    var activePulse by remember { mutableStateOf<RfPulseType?>(null) }
    LaunchedEffect(rfPulseFlow) {
        rfPulseFlow.collect { pulse ->
            activePulse = pulse
            delay(320)
            activePulse = null
        }
    }

    val antennaColor by animateColorAsState(
        targetValue = when (activePulse) {
            RfPulseType.TX -> c.warn
            RfPulseType.RX -> c.accent
            null -> if (session.isConnected) c.textSecondary else c.textSecondary.copy(alpha = 0.4f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "rfAntenna"
    )

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var clockText by remember { mutableStateOf(timeFormatter.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = timeFormatter.format(Date())
            delay(5_000L)
        }
    }

    val transportBadge = when (session.transportState) {
        is TransportState.Connected -> when (session.transportType) {
            TransportType.BLE -> "BLE"
            TransportType.USB_SERIAL -> "USB"
            TransportType.TCP_WIFI -> "TCP"
            TransportType.DEMO -> "DEMO"
            null -> "OK"
        }
        is TransportState.Connecting -> "…"
        is TransportState.Error -> "ERR"
        TransportState.Disconnected -> s.disconnected
    }

    val notice = session.notice

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.navBarBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(onClick = onBarClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (notice != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (notice.isError) c.danger else c.accent)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = notice.text,
                        style = t.body.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (canNavigateBack) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable(onClick = onBackClick),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "‹",
                                color = c.accent,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = t.titlePage,
                        color = tabColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showAntenna) {
                        Spacer(Modifier.width(6.dp))
                        RfAntennaBadge(
                            color = antennaColor,
                            isPulsing = activePulse != null,
                            pulseType = activePulse,
                            onClick = onAntennaClick
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val uptimeText = session.coreStats?.uptimeSeconds?.let { sec ->
                    val d = sec / 86400
                    val h = (sec % 86400) / 3600
                    val m = (sec % 3600) / 60
                    when {
                        d > 0 -> "up ${d}d${h}h"
                        h > 0 -> "up ${h}h${m}m"
                        else -> "up ${m}m"
                    }
                }
                if (uptimeText != null && session.isConnected) {
                    Text(
                        text = uptimeText,
                        style = t.monoData.copy(fontSize = 10.sp),
                        color = c.accent
                    )
                }
                Text(
                    text = clockText,
                    style = t.monoData,
                    color = c.textPrimary
                )

                val isConn = session.isConnected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .background(if (isConn) c.accentSoft else c.surfaceAlt)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = transportBadge,
                        style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (isConn) c.accent else c.textSecondary
                    )
                }

                val battPct = session.batteryPercent
                if (battPct != null && isConn) {
                    val battColor = when {
                        battPct <= 15 -> c.danger
                        battPct <= 30 -> c.warn
                        else -> c.ok
                    }
                    Box(
                        modifier = Modifier
                            .border(1.5.dp, battColor, RoundedCornerShape(CairnRadii.xs))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "$battPct%",
                            style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = battColor
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.border.copy(alpha = 0.5f))
        )
    }
}

@Composable
private fun RfAntennaBadge(
    color: Color,
    isPulsing: Boolean,
    pulseType: RfPulseType?,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(CairnRadii.xs))
            .background(if (isPulsing) color.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.36f
            val strokeWidth = w * 0.10f

            // Antenna mast + base
            drawLine(
                color = color,
                start = Offset(cx, cy),
                end = Offset(cx, h * 0.92f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(cx - w * 0.18f, h * 0.92f),
                end = Offset(cx + w * 0.18f, h * 0.92f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            // Feed point dot
            drawCircle(
                color = color,
                radius = w * 0.09f,
                center = Offset(cx, cy)
            )

            // Inner waves (always shown)
            val innerR = w * 0.24f
            val innerAlpha = if (isPulsing) 1f else 0.75f
            drawArc(
                color = color.copy(alpha = innerAlpha),
                startAngle = -50f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color.copy(alpha = innerAlpha),
                startAngle = 130f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round)
            )

            // Outer waves (highlighted on TX/RX pulse)
            val outerR = w * 0.42f
            val outerAlpha = when (pulseType) {
                RfPulseType.TX, RfPulseType.RX -> 1f
                null -> 0.35f
            }
            drawArc(
                color = color.copy(alpha = outerAlpha),
                startAngle = -55f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color.copy(alpha = outerAlpha),
                startAngle = 125f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round)
            )
        }
    }
}

private enum class ZeroHopWindow(val minutes: Int?) {
    FIFTEEN_MIN(15),
    ONE_HOUR(60),
    ALL(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroHopRepeatersSheet(
    session: RadioSessionState,
    contacts: List<ContactEntity>,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onScanZeroHop: () -> Unit,
    onSelectContact: (ContactEntity) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var window by remember { mutableStateOf(ZeroHopWindow.FIFTEEN_MIN) }
    val nowMs = remember(session.zeroHopDiscovered, contacts, window) { System.currentTimeMillis() }
    val nowSec = nowMs / 1000L

    val filteredScan = remember(session.zeroHopDiscovered, window, nowMs) {
        val rptOnly = session.zeroHopDiscovered.filter {
            it.nodeType == com.cairn.meshcore.protocol.ContactType.REPEATER
        }
        val mins = window.minutes
        if (mins == null) {
            rptOnly
        } else {
            val cutoffMs = nowMs - mins * 60_000L
            rptOnly.filter { it.seenAtMs >= cutoffMs }
        }
    }

    val directNodes = remember(contacts, window, nowSec) {
        val mins = window.minutes
        val cutoffSec = mins?.let { nowSec - it * 60L }
        contacts
            .filter { node ->
                node.typeCode == com.cairn.meshcore.protocol.MeshCoreConstants.ADV_TYPE_REPEATER &&
                    node.outPathLen == 0 &&
                    !node.isBlocked && (
                    cutoffSec == null || GeoHelpers.resolveContactLastSeen(node, nowSec) >= cutoffSec
                )
            }
            .sortedByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPolish) "Repeatery w zasięgu 0-hop" else "Direct repeaters (0-hop)",
                        style = t.titleCard,
                        color = c.textPrimary
                    )
                    Text(
                        text = buildString {
                            append(
                                if (isPolish) "Repeatery słyszane bezpośrednio"
                                else "Repeaters heard directly"
                            )
                            val lastScan = session.lastZeroHopScanMs
                            if (lastScan != null) {
                                val mins = ((System.currentTimeMillis() - lastScan) / 60_000L).coerceAtLeast(0L)
                                val ago = if (mins == 0L) {
                                    if (isPolish) "teraz" else "just now"
                                } else {
                                    if (isPolish) "$mins min temu" else "${mins}m ago"
                                }
                                append(if (isPolish) " · skan: $ago" else " · scan: $ago")
                            }
                        },
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onScanZeroHop,
                    enabled = session.isConnected && !session.isDiscoveringZeroHop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.background,
                        disabledContainerColor = c.surfaceAlt,
                        disabledContentColor = c.textSecondary
                    ),
                    shape = RoundedCornerShape(CairnRadii.sm)
                ) {
                    if (session.isDiscoveringZeroHop) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = c.accent
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPolish) "Skanowanie..." else "Scanning...",
                            style = t.bodySmall.copy(fontWeight = FontWeight.Bold)
                        )
                    } else {
                        Text(
                            text = if (isPolish) "Skanuj 0-hop" else "Scan 0-hop",
                            style = t.bodySmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ZeroHopWindow.entries.forEach { w ->
                    val active = window == w
                    val label = when (w) {
                        ZeroHopWindow.FIFTEEN_MIN -> "15 min"
                        ZeroHopWindow.ONE_HOUR -> "1 h"
                        ZeroHopWindow.ALL -> if (isPolish) "Wszystkie" else "All"
                    }
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.xs),
                        color = if (active) c.accentSoft else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (active) c.accent else c.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(CairnRadii.xs))
                            .clickable { window = w }
                    ) {
                        Text(
                            text = label,
                            style = t.monoData,
                            color = if (active) c.accent else c.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredScan.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isPolish) "WYNIKI SKANU 0-HOP (${filteredScan.size})" else "0-HOP SCAN RESULTS (${filteredScan.size})",
                            style = t.labelCaps,
                            color = c.accent
                        )
                    }
                    items(filteredScan, key = { "scan_${it.publicKeyHex}" }) { entry ->
                        val matched = contacts.firstOrNull {
                            it.publicKeyHex.equals(entry.publicKeyHex, ignoreCase = true) ||
                                it.publicKeyHex.startsWith(entry.publicKeyHex.take(12), ignoreCase = true)
                        }
                        ZeroHopScanRow(
                            entry = entry,
                            isPolish = isPolish,
                            onClick = { if (matched != null) onSelectContact(matched) }
                        )
                    }
                }

                item {
                    Text(
                        text = if (isPolish) "BEZPOŚREDNIE Z KONTAKTÓW (${directNodes.size})" else "DIRECT FROM CONTACTS (${directNodes.size})",
                        style = t.labelCaps,
                        color = c.textSecondary
                    )
                }

                if (directNodes.isEmpty()) {
                    item {
                        Text(
                            text = if (isPolish) {
                                "Brak repeaterów 0-hop w wybranym oknie czasu. Użyj „Skanuj 0-hop” lub przełącz na „1 h” / „Wszystkie”."
                            } else {
                                "No 0-hop repeaters in the selected time window. Tap \"Scan 0-hop\" or switch to \"1 h\" / \"All\"."
                            },
                            style = t.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(directNodes, key = { "dir_${it.publicKeyHex}" }) { node ->
                        val nodeType = com.cairn.meshcore.protocol.ContactType.fromCode(node.typeCode)
                        val typeColor = when (nodeType) {
                            com.cairn.meshcore.protocol.ContactType.REPEATER -> c.warn
                            com.cairn.meshcore.protocol.ContactType.ROOM -> c.tabChats
                            com.cairn.meshcore.protocol.ContactType.SENSOR -> c.ok
                            else -> c.tabNodes
                        }
                        val lastSeen = GeoHelpers.resolveContactLastSeen(node, nowSec)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .background(c.surfaceAlt)
                                .border(1.dp, c.border, RoundedCornerShape(CairnRadii.sm))
                                .clickable { onSelectContact(node) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = nodeType.shortLabel(),
                                        style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = typeColor
                                    )
                                    Text(
                                        text = node.name,
                                        style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(node.prefixHex.uppercase())
                                        if (lastSeen > 0L) {
                                            append(" • ")
                                            append(GeoHelpers.formatContactLastSeen(lastSeen, isPolish, nowSec))
                                        }
                                    },
                                    style = t.monoData.copy(fontSize = 10.sp),
                                    color = c.textSecondary
                                )
                            }
                            Text(
                                text = "0-hop",
                                style = t.monoData,
                                color = c.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroHopScanRow(
    entry: ZeroHopDiscoveryEntry,
    isPolish: Boolean,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val mins = ((System.currentTimeMillis() - entry.seenAtMs) / 60_000L).coerceAtLeast(0L)
    val seenAgo = if (mins == 0L) {
        if (isPolish) "teraz" else "just now"
    } else {
        if (isPolish) "$mins min temu" else "${mins}m ago"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CairnRadii.sm))
            .background(c.accentSoft)
            .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(CairnRadii.sm))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.nodeType.shortLabel(),
                    style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = c.accent
                )
                Text(
                    text = entry.name,
                    style = t.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${entry.publicKeyHex.take(12).uppercase()} • RSSI ${entry.rssiDbm} dBm • $seenAgo",
                style = t.monoData.copy(fontSize = 10.sp),
                color = c.textSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = String.format(Locale.US, "RX %.1f dB", entry.snrDb),
                style = t.monoData,
                color = if (entry.snrDb >= 0.0) c.ok else c.warn
            )
            Text(
                text = String.format(Locale.US, "TX %.1f dB", entry.remoteSnrDb),
                style = t.monoData.copy(fontSize = 10.sp),
                color = c.textSecondary
            )
        }
    }
}
