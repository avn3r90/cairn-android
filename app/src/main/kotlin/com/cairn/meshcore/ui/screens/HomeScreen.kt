package com.cairn.meshcore.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.local.BatterySampleEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.data.session.RadioSessionState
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
    onNavigateTab: (CairnTab) -> Unit,
    onOpenConnect: () -> Unit,
    onOpenQuickPanel: () -> Unit,
    onOpenSpectrum: () -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val columns = if (isWideScreen) 3 else 2

    val clockText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateText = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()) }
    val uptimeText = session.coreStats?.uptimeSeconds?.let { sec ->
        val d = sec / 86400
        val h = (sec % 86400) / 3600
        val m = (sec % 3600) / 60
        when {
            d > 0 -> "up ${d}d ${h}h"
            h > 0 -> "up ${h}h ${m}m"
            else -> "up ${m}m"
        }
    } ?: "up --"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        val spectrumHeight = (maxHeight - 545.dp).coerceIn(136.dp, 240.dp)

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Clock & date header
        item(span = { GridItemSpan(columns) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenQuickPanel() }
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = clockText,
                        style = t.displayClock,
                        color = c.textPrimary
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = dateText, style = t.titleCard, color = c.textPrimary)
                        Text(text = uptimeText, style = t.monoData, color = c.accent)
                    }
                }

                // Telemetry strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .background(c.surface)
                        .border(c.borderWidth, c.border, RoundedCornerShape(CairnRadii.sm))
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
                modifier = Modifier.fillMaxWidth().height(126.dp),
                onClick = onOpenQuickPanel
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.Power, null, tint = c.ok, modifier = Modifier.size(16.dp))
                    Text(text = s.cardBattery, style = t.labelCaps, color = c.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
                val pctStr = session.batteryPercent?.let { "$it%" } ?: "--%"
                val mvStr = session.battery?.let { "${"%.2f".format(it.batteryVolts)} V" } ?: s.noData
                Text(text = pctStr, style = t.metricLarge, color = c.textPrimary)
                Text(text = mvStr, style = t.monoData, color = c.textSecondary)
                Spacer(Modifier.weight(1f))
                BatterySparkline(
                    samples = batteryHistory,
                    lineColor = c.ok,
                    modifier = Modifier.fillMaxWidth().height(22.dp)
                )
            }
        }

        // 2. Chats
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                onClick = { onNavigateTab(CairnTab.CHATS) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(CairnIcons.Chat, null, tint = c.tabChats, modifier = Modifier.size(16.dp))
                        Text(text = s.cardChats, style = t.labelCaps, color = c.textSecondary)
                    }
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.pill))
                                .background(c.ok)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = unreadCount.toString(),
                                style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = c.onAccent
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (recentMessages.isEmpty()) {
                    Text(text = s.noData, style = t.bodySmall, color = c.textDim)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        recentMessages.take(3).forEach { msg ->
                            val prefix = when {
                                msg.isOutgoing -> if (s.cardChats == "CZATY") "Ja" else "Me"
                                !msg.senderName.isNullOrBlank() -> msg.senderName
                                else -> msg.conversationKey.take(6)
                            }
                            Text(
                                text = "$prefix: ${msg.text}",
                                style = t.bodySmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Nodes
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(126.dp),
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
                Text(text = contacts.size.toString(), style = t.metricLarge, color = c.textPrimary)
                val lastContact = contacts.firstOrNull()
                Text(
                    text = lastContact?.let { "ost: ${it.name}" } ?: s.noData,
                    style = t.bodySmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4. Radio LoRa
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(126.dp),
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

        // 5. GPS / Map
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                onClick = { onNavigateTab(CairnTab.MAP) }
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
                    text = if (hasPos) "Fix" else "--",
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
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                onClick = onOpenConnect
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CairnIcons.Wifi, null, tint = c.accent, modifier = Modifier.size(16.dp))
                    Text(text = s.cardConnection, style = t.labelCaps, color = c.textSecondary)
                }
                Spacer(Modifier.height(6.dp))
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
                val pin = session.deviceInfo?.blePin?.takeIf { it > 0 }
                if (pin != null) {
                    Text(text = "PIN: $pin", style = t.monoData, color = c.accent)
                }
            }
        }

        // 7. Live Traffic Log
        item(span = { GridItemSpan(columns) }) {
            val latest = recentPackets.firstOrNull()
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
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

        // 8. RF Channel Spectrum & Waterfall (CAIRN-style, adaptive bottom tile)
        item(span = { GridItemSpan(columns) }) {
            CairnSpectrumTile(
                session = session,
                recentPackets = recentPackets,
                modifier = Modifier.fillMaxWidth().height(spectrumHeight),
                onClick = onOpenSpectrum
            )
        }
    }
    }
}

@Composable
private fun CairnSpectrumTile(
    session: RadioSessionState,
    recentPackets: List<PacketLogEntity>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val freqLabel = session.selfInfo?.let { "${"%.3f".format(Locale.US, it.freqMHz)} MHz" } ?: "---.--- MHz"
    val noiseDbm = session.radioStats?.noiseFloorDbm ?: -115
    val lastRssi = session.radioStats?.lastRssiDbm ?: recentPackets.firstOrNull()?.rssiDbm ?: noiseDbm

    CairnCard(
        modifier = modifier,
        accentOverride = c.accent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = "SPECTRUM · CH", style = t.labelCaps, color = c.accent)
                Text(text = freqLabel, style = t.monoData, color = c.ok)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "live", style = t.monoData.copy(fontSize = 10.sp), color = c.accent)
                Text(text = "avg", style = t.monoData.copy(fontSize = 10.sp), color = c.textPrimary)
                Text(text = "peak", style = t.monoData.copy(fontSize = 10.sp), color = c.warn)
            }
        }
        Spacer(Modifier.height(4.dp))

        val bins = 64
        val packetSamples = remember(recentPackets, noiseDbm, lastRssi) {
            val base = FloatArray(bins) { noiseDbm.toFloat() }
            // Center channel energy from live radio stats + recent RX packets
            val recent = recentPackets.take(bins)
            recent.forEachIndexed { idx, pkt ->
                val targetBin = ((bins / 2) + ((idx - recent.size / 2) / 2)).coerceIn(2, bins - 3)
                base[targetBin] = maxOf(base[targetBin], pkt.rssiDbm.toFloat())
                // Slight skirt around channel center
                base[targetBin - 1] = maxOf(base[targetBin - 1], (pkt.rssiDbm - 8).toFloat())
                base[targetBin + 1] = maxOf(base[targetBin + 1], (pkt.rssiDbm - 8).toFloat())
            }
            base[bins / 2] = maxOf(base[bins / 2], lastRssi.toFloat())
            base
        }

        // Top spectrum trace (live / avg / peak)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f)
                .clip(RoundedCornerShape(CairnRadii.xs))
                .background(Color(0xFF060A0E))
                .border(1.dp, c.border, RoundedCornerShape(CairnRadii.xs))
        ) {
            val w = size.width
            val h = size.height
            fun dbmToY(dbm: Float): Float {
                val clamped = dbm.coerceIn(-120f, -60f)
                val norm = (clamped - (-120f)) / 60f
                return h - (norm * h * 0.88f) - 4f
            }

            // Horizontal dBm grid lines (-70, -90, -110)
            listOf(-70f, -90f, -110f).forEach { lvl ->
                val y = dbmToY(lvl)
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            // Center CH marker
            drawLine(
                color = c.ok.copy(alpha = 0.65f),
                start = Offset(w / 2f, 0f),
                end = Offset(w / 2f, h),
                strokeWidth = 2f
            )

            // Live step trace + fill
            val stepW = w / bins
            val livePath = Path()
            val fillPath = Path()
            val avgPath = Path()
            packetSamples.forEachIndexed { idx, dbm ->
                val x = idx * stepW
                val y = dbmToY(dbm)
                val avgY = dbmToY((dbm + noiseDbm) / 2f)
                if (idx == 0) {
                    livePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                    avgPath.moveTo(x, avgY)
                } else {
                    livePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                    avgPath.lineTo(x, avgY)
                }
                if (dbm > noiseDbm + 6f) {
                    drawCircle(
                        color = c.warn,
                        radius = 2.5f,
                        center = Offset(x + stepW / 2f, y - 3f)
                    )
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(fillPath, color = c.accent.copy(alpha = 0.18f))
            drawPath(avgPath, color = c.textPrimary.copy(alpha = 0.65f), style = Stroke(width = 1.5f))
            drawPath(livePath, color = c.accent, style = Stroke(width = 2.2f))
        }

        Spacer(Modifier.height(3.dp))

        // Bottom Waterfall
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .clip(RoundedCornerShape(CairnRadii.xs))
                .background(Color(0xFF140826))
        ) {
            val rows = 14
            val rowH = size.height / rows
            val colW = size.width / bins
            for (r in 0 until rows) {
                val pkt = recentPackets.getOrNull(r)
                val rowBase = noiseDbm.toFloat()
                for (col in 0 until bins) {
                    val isCenter = kotlin.math.abs(col - bins / 2) <= 1
                    val dbm = if (pkt != null && isCenter) pkt.rssiDbm.toFloat() else rowBase
                    val norm = ((dbm - (-120f)) / 60f).coerceIn(0f, 1f)
                    val cellColor = when {
                        norm > 0.72f -> Color(0xFFFDE047)
                        norm > 0.50f -> Color(0xFFF59E0B)
                        norm > 0.30f -> Color(0xFF9D2A6B)
                        isCenter -> Color(0xFF3A125E)
                        else -> Color(0xFF190A2E)
                    }
                    drawRect(
                        color = cellColor,
                        topLeft = Offset(col * colW, r * rowH),
                        size = Size(colW + 0.5f, rowH + 0.5f)
                    )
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
