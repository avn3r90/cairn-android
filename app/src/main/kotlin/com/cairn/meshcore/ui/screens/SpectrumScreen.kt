package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import java.util.Locale

@Composable
fun SpectrumScreen(
    session: RadioSessionState,
    recentPackets: List<PacketLogEntity>,
    isPolish: Boolean
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    var paused by remember { mutableStateOf(false) }
    var frozenPackets by remember { mutableStateOf(recentPackets) }
    val activePackets = if (paused) frozenPackets else recentPackets.also { frozenPackets = it }

    val self = session.selfInfo
    val noiseDbm = session.radioStats?.noiseFloorDbm ?: -115
    val lastRssi = session.radioStats?.lastRssiDbm ?: activePackets.firstOrNull()?.rssiDbm ?: noiseDbm
    val lastSnr = session.radioStats?.lastSnrDb ?: activePackets.firstOrNull()?.snrDb
    val freqStr = self?.let { "${"%.3f".format(Locale.US, it.freqMHz)} MHz" } ?: "---.--- MHz"
    val bwStr = self?.let { "${"%.1f".format(Locale.US, it.bwKHz)} kHz · SF${it.sf}" } ?: "--"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val isLandscape = maxWidth > maxHeight

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar: channel info, live/avg/peak legend & Pause button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "CH $freqStr", style = t.titleCard, color = c.ok)
                        Text(text = bwStr, style = t.monoData, color = c.textSecondary)
                    }
                    Text(
                        text = "Noise: $noiseDbm dBm · RSSI: $lastRssi dBm" +
                            (lastSnr?.let { " · SNR: ${"%.1f".format(Locale.US, it)} dB" } ?: ""),
                        style = t.monoData,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isLandscape) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("live", style = t.monoData, color = c.accent)
                            Text("avg", style = t.monoData, color = c.textPrimary)
                            Text("peak", style = t.monoData, color = c.warn)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (paused) c.warn.copy(alpha = 0.22f) else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (paused) c.warn else c.accent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable {
                                if (!paused) frozenPackets = recentPackets
                                paused = !paused
                            }
                    ) {
                        Text(
                            text = if (paused) (if (isPolish) "Wznów" else "Resume") else (if (isPolish) "Pauza" else "Pause"),
                            style = t.labelCaps,
                            color = if (paused) c.warn else c.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            val bins = 72
            val packetSamples = remember(activePackets, noiseDbm, lastRssi) {
                val base = FloatArray(bins) { noiseDbm.toFloat() }
                val recent = activePackets.take(bins)
                recent.forEachIndexed { idx, pkt ->
                    val targetBin = ((bins / 2) + ((idx - recent.size / 2) / 2)).coerceIn(2, bins - 3)
                    base[targetBin] = maxOf(base[targetBin], pkt.rssiDbm.toFloat())
                    base[targetBin - 1] = maxOf(base[targetBin - 1], (pkt.rssiDbm - 7).toFloat())
                    base[targetBin + 1] = maxOf(base[targetBin + 1], (pkt.rssiDbm - 7).toFloat())
                }
                base[bins / 2] = maxOf(base[bins / 2], lastRssi.toFloat())
                base
            }

            // Main Spectrum & Waterfall area (adapts cleanly to portrait & landscape)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // dBm Y-axis labels
                Column(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("-60", "-75", "-90", "-105", "-120").forEach { lbl ->
                        Text(text = lbl, style = t.monoData.copy(fontSize = 10.sp), color = c.textSecondary)
                    }
                    Spacer(Modifier.weight(0.65f))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Spectrum trace
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (isLandscape) 0.52f else 0.56f)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .background(Color(0xFF060A0E))
                            .border(1.dp, c.border, RoundedCornerShape(CairnRadii.sm))
                    ) {
                        val w = size.width
                        val h = size.height
                        fun dbmToY(dbm: Float): Float {
                            val clamped = dbm.coerceIn(-120f, -60f)
                            val norm = (clamped - (-120f)) / 60f
                            return h - (norm * h * 0.90f) - 4f
                        }

                        listOf(-70f, -80f, -90f, -100f, -110f).forEach { lvl ->
                            val y = dbmToY(lvl)
                            drawLine(
                                color = Color.White.copy(alpha = 0.08f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                        }

                        drawLine(
                            color = c.ok.copy(alpha = 0.70f),
                            start = Offset(w / 2f, 0f),
                            end = Offset(w / 2f, h),
                            strokeWidth = 2f
                        )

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
                                    radius = 3f,
                                    center = Offset(x + stepW / 2f, y - 4f)
                                )
                            }
                        }
                        fillPath.lineTo(w, h)
                        fillPath.close()

                        drawPath(fillPath, color = c.accent.copy(alpha = 0.18f))
                        drawPath(avgPath, color = c.textPrimary.copy(alpha = 0.65f), style = Stroke(width = 1.6f))
                        drawPath(livePath, color = c.accent, style = Stroke(width = 2.4f))
                    }

                    // Waterfall
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (isLandscape) 0.48f else 0.44f)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .background(Color(0xFF140826))
                            .border(1.dp, c.border, RoundedCornerShape(CairnRadii.sm))
                    ) {
                        val rows = 28
                        val rowH = size.height / rows
                        val colW = size.width / bins
                        for (r in 0 until rows) {
                            val pkt = activePackets.getOrNull(r)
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

            // Bottom latest packet summary
            val latest = activePackets.firstOrNull()
            Text(
                text = latest?.let {
                    "${it.summary} · RSSI ${it.rssiDbm} dBm · SNR ${"%.1f".format(Locale.US, it.snrDb)} dB · ${it.hopCount} hop"
                } ?: (if (isPolish) "Oczekiwanie na pakiety RX..." else "Waiting for RX packets..."),
                style = t.monoData,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
