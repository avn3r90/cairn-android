package com.cairn.meshcore.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPanelSheet(
    session: RadioSessionState,
    onDismiss: () -> Unit,
    onOpenConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onAdvertZeroHop: () -> Unit,
    onAdvertFlood: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onOpenThemes: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary,
        shape = RoundedCornerShape(topStart = CairnRadii.lg, topEnd = CairnRadii.lg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = s.quickPanelTitle, style = t.titlePage, color = c.accent)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CairnCard(
                    modifier = Modifier.weight(1f),
                    isActive = session.isConnected,
                    onClick = {
                        onDismiss()
                        if (session.isConnected) onDisconnect() else onOpenConnect()
                    }
                ) {
                    Icon(CairnIcons.Bluetooth, null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (session.isConnected) s.disconnectAction else s.connectAction,
                        style = t.titleCard,
                        color = c.textPrimary
                    )
                    Text(
                        text = session.transportType?.name ?: s.disconnected,
                        style = t.monoData,
                        color = c.textSecondary
                    )
                }

                CairnCard(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onOpenThemes()
                    }
                ) {
                    Icon(CairnIcons.Palette, null, tint = c.tabNodes, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(text = s.quickTheme, style = t.titleCard, color = c.textPrimary)
                    Text(text = c.themeId.displayName, style = t.monoData, color = c.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CairnCard(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onAdvertZeroHop()
                        onDismiss()
                    }
                ) {
                    Icon(CairnIcons.Radio, null, tint = c.warn, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(text = s.quickAdvertZero, style = t.titleCard, color = c.textPrimary)
                }

                CairnCard(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onAdvertFlood()
                        onDismiss()
                    }
                ) {
                    Icon(CairnIcons.Radio, null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(text = s.quickAdvertFlood, style = t.titleCard, color = c.textPrimary)
                }
            }

            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onRefreshTelemetry()
                    onDismiss()
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(CairnIcons.Power, null, tint = c.ok, modifier = Modifier.size(20.dp))
                    Text(text = s.quickRefresh, style = t.titleCard, color = c.textPrimary)
                }
            }
        }
    }
}
