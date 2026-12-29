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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        val spectrumHeight = (maxHeight - 475.dp).coerceIn(155.dp, 240.dp)

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

        // 8. WadaMesh-style RF Spectrum & Waterfall tile
        item(span = { GridItemSpan(columns) }) {
            CairnSpectrumTile(
                session = session,
                recentPackets = recentPackets,
                modifier = Modifier.fillMaxWidth().height(spectrumHeight)
            )
        }
    }
    }
}

@Composable
private fun CairnSpectrumTile(
    session: RadioSessionState,
    recentPackets: List<PacketLogEntity>,
    modifier: Modifier = Modifier
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val freqLabel = session.selfInfo?.let { "${"%.3f".format(Locale.US, it.freqMHz)} MHz" } ?: "---.--- MHz"
    val rbwLabel = session.selfInfo?.let { "RBW ${it.bwKHz.toInt()}k" } ?: "RBW --"
    val noiseDbm = session.radioStats?.noiseFloorDbm ?: -134
    val lastRssi = session.radioStats?.lastRssiDbm ?: recentPackets.firstOrNull()?.rssiDbm ?: noiseDbm
    val peakDbm = recentPackets.take(24).maxOfOrNull { it.rssiDbm } ?: session.radioStats?.lastRssiDbm

    CairnCard(
        modifier = modifier,
        accentOverride = c.accent
    ) {
        // WadaMesh top bar: RBW, span/CH, peak
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = rbwLabel, style = t.monoData, color = c.textSecondary)
                Text(text = "CH $freqLabel", style = t.monoData, color = c.textSecondary)
            }
            Text(
                text = if (peakDbm != null) "peak $peakDbm" else "peak --",
                style = t.monoData,
                color = c.warn
            )
        }
        Spacer(Modifier.height(4.dp))

        val bins = 64
        val packetSamples = remember(recentPackets, noiseDbm, lastRssi) {
            val base = FloatArray(bins) { noiseDbm.toFloat().coerceIn(-134f, -80f) }
            val recent = recentPackets.take(bins)
            recent.forEachIndexed { idx, pkt ->
                val targetBin = ((bins / 2) + ((idx - recent.size / 2) / 2)).coerceIn(2, bins - 3)
                base[targetBin] = maxOf(base[targetBin], pkt.rssiDbm.toFloat())
                base[targetBin - 1] = maxOf(base[targetBin - 1], (pkt.rssiDbm - 8).toFloat())
                base[targetBin + 1] = maxOf(base[targetBin + 1], (pkt.rssiDbm - 8).toFloat())
            }
            base[bins / 2] = maxOf(base[bins / 2], lastRssi.toFloat())
            base
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Left dBm axis + rainbow color legend bar (WadaMesh style)
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Column(
                    modifier = Modifier.weight(0.45f),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("-80", style = t.monoData.copy(fontSize = 9.sp), color = c.textSecondary)
                    Text("-107", style = t.monoData.copy(fontSize = 9.sp), color = c.textSecondary)
                    Text("-134", style = t.monoData.copy(fontSize = 9.sp), color = c.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .width(10.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        Color(0xFFFF1E1E),
                        Color(0xFFFFFF00),
                        Color(0xFF00FF3B),
                        Color(0xFF00F0FF),
                        Color(0xFF002BFF)
                    ).forEach { barCol ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(barCol)
                        )
                    }
                }
            }

            // Right plots: top cyan line + bottom blue rainbow waterfall
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.45f)
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .background(Color(0xFF070C10))
                        .border(1.dp, c.border, RoundedCornerShape(CairnRadii.xs))
                ) {
                    val w = size.width
                    val h = size.height
                    fun dbmToY(dbm: Float): Float {
                        val clamped = dbm.coerceIn(-134f, -80f)
                        val norm = (clamped - (-134f)) / 54f
                        return h - (norm * h * 0.88f) - 3f
                    }
                    listOf(-80f, -107f, -134f).forEach { lvl ->
                        val y = dbmToY(lvl)
                        drawLine(
                            color = Color.White.copy(alpha = 0.09f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                    }
                    val stepW = w / bins
                    val livePath = Path()
                    packetSamples.forEachIndexed { idx, dbm ->
                        val x = idx * stepW
                        val y = dbmToY(dbm)
                        if (idx == 0) livePath.moveTo(x, y) else livePath.lineTo(x, y)
                    }
                    drawPath(livePath, color = Color(0xFF22D3EE), style = Stroke(width = 2.0f))
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.55f)
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .background(Color(0xFF0012FF))
                ) {
                    val rows = 16
                    val rowH = size.height / rows
                    val colW = size.width / bins
                    for (r in 0 until rows) {
                        val pkt = recentPackets.getOrNull(r)
                        val rowBase = noiseDbm.toFloat().coerceIn(-134f, -80f)
                        for (col in 0 until bins) {
                            val isCenter = kotlin.math.abs(col - bins / 2) <= 2
                            val dbm = if (pkt != null && isCenter) pkt.rssiDbm.toFloat() else rowBase
                            val norm = ((dbm - (-134f)) / 54f).coerceIn(0f, 1f)
                            val cellColor = when {
                                norm > 0.78f -> Color(0xFFFF1E1E)
                                norm > 0.58f -> Color(0xFFFFFF00)
                                norm > 0.40f -> Color(0xFF00FF3B)
                                norm > 0.24f -> Color(0xFF00F0FF)
                                else -> Color(0xFF0012FF)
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
