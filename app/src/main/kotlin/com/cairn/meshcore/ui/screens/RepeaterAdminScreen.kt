package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepeaterAdminScreen(
    contact: ContactEntity,
    session: RadioSessionState,
    isPolish: Boolean,
    onLogin: (String) -> Unit,
    onRequestStatus: () -> Unit,
    onRequestTelemetry: () -> Unit,
    onSendCli: (String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var password by remember(contact.publicKeyHex) { mutableStateOf("") }
    var cliInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header & Auth card
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.warn) {
                Text(text = contact.name, style = t.titlePage, color = c.warn)
                Text(
                    text = "${contact.prefixHex.uppercase()} · ${if (contact.outPathLen == 0xFF) "Flood" else "${contact.outPathLen and 63} hop"}",
                    style = t.monoData,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isPolish) "Hasło admina" else "Admin password", style = t.bodySmall) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.warn,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onLogin(password) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.warn, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Zaloguj" else "Login", style = t.titleCard)
                    }
                }
            }
        }

        // Quick remote queries
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestStatus,
                    colors = ButtonDefaults.buttonColors(containerColor = c.surface, contentColor = c.accent),
                    border = BorderStroke(1.5.dp, c.accent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text(if (isPolish) "Status" else "Status", style = t.titleCard)
                }
                Button(
                    onClick = onRequestTelemetry,
                    colors = ButtonDefaults.buttonColors(containerColor = c.surface, contentColor = c.ok),
                    border = BorderStroke(1.5.dp, c.ok),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text(if (isPolish) "Telemetria LPP" else "Telemetry LPP", style = t.titleCard)
                }
            }
        }

        // Repeater Status Card
        session.repeaterStatus?.let { st ->
            item {
                CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.accent) {
                    Text(
                        text = if (isPolish) "STATUS REPEATERA" else "REPEATER STATUS",
                        style = t.labelCaps,
                        color = c.accent
                    )
                    Spacer(Modifier.height(6.dp))
                    val upH = st.uptimeSec / 3600
                    val upD = upH / 24
                    Text(
                        text = "Bateria: ${"%.2f".format(java.util.Locale.US, st.batteryMv / 1000.0)} V (${st.batteryMv} mV) · Uptime: ${upD}d ${upH % 24}h",
                        style = t.monoData,
                        color = c.textPrimary
                    )
                    Text(
                        text = "Noise: ${st.noiseFloorDbm} dBm · RSSI: ${st.lastRssiDbm} dBm · SNR: ${"%.1f".format(java.util.Locale.US, st.lastSnrDb)} dB",
                        style = t.monoData,
                        color = c.textSecondary
                    )
                    Text(
                        text = "RX: ${st.nbRecv} (F:${st.recvFlood} D:${st.recvDirect}) · TX: ${st.nbSent} (F:${st.sentFlood} D:${st.sentDirect})",
                        style = t.monoData,
                        color = c.textSecondary
                    )
                    Text(
                        text = "Kolejka TX: ${st.txQueueLen} · Airtime: ${st.airtimeSec}s · Błędy: ${st.errEvents}",
                        style = t.monoData,
                        color = c.textSecondary
                    )
                }
            }
        }

        // CayenneLPP Telemetry Readings
        if (session.repeaterTelemetry.isNotEmpty()) {
            item {
                CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.ok) {
                    Text(
                        text = if (isPolish) "TELEMETRIA (CayenneLPP)" else "TELEMETRY (CayenneLPP)",
                        style = t.labelCaps,
                        color = c.ok
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        session.repeaterTelemetry.forEach { r ->
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = c.surfaceAlt,
                                border = BorderStroke(1.dp, c.ok.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(text = "CH${r.channel} ${r.label}", style = t.labelCaps, color = c.textSecondary)
                                    Text(text = r.valueText, style = t.monoData, color = c.ok)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Remote CLI Console
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isPolish) "KONSOLA CLI REPEATERA" else "REPEATER CLI CONSOLE",
                    style = t.labelCaps,
                    color = c.warn
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ver", "clock", "neighbors", "get freq", "stats-core", "reboot").forEach { cmd ->
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.surfaceAlt,
                            border = BorderStroke(1.dp, c.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .clickable { onSendCli(cmd) }
                        ) {
                            Text(
                                text = cmd,
                                style = t.monoData,
                                color = c.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cliInput,
                        onValueChange = { cliInput = it },
                        placeholder = { Text("np. get tx", style = t.monoData) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (cliInput.isNotBlank()) {
                                onSendCli(cliInput)
                                cliInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("CLI", style = t.titleCard)
                    }
                }

                if (session.repeaterCliHistory.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = c.background,
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            session.repeaterCliHistory.takeLast(12).forEach { (dir, line) ->
                                val col = when (dir) {
                                    ">" -> c.accent
                                    "!" -> c.danger
                                    else -> c.ok
                                }
                                Text(text = "$dir $line", style = t.monoData, color = col)
                            }
                        }
                    }
                }
            }
        }
    }
}
