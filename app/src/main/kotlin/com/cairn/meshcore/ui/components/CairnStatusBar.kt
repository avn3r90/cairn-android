package com.cairn.meshcore.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.data.session.RfPulseType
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
    onBackClick: () -> Unit = {},
    onBarClick: () -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    var pulseColor by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(rfPulseFlow) {
        rfPulseFlow.collect { pulse ->
            pulseColor = if (pulse == RfPulseType.TX) c.warn else c.accent
            delay(280)
            pulseColor = null
        }
    }

    val lineColor by animateColorAsState(
        targetValue = pulseColor ?: tabColor.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = 150),
        label = "rfLine"
    )

    val clockText = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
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
                        overflow = TextOverflow.Ellipsis
                    )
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
                .height(2.dp)
                .background(lineColor)
        )
    }
}
