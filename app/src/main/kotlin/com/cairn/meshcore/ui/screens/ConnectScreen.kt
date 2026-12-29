package com.cairn.meshcore.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.data.local.SavedCompanionEntry
import com.cairn.meshcore.data.transport.BleScanDevice
import com.cairn.meshcore.data.transport.BleScanner
import com.cairn.meshcore.data.transport.UsbSerialDeviceInfo
import com.cairn.meshcore.data.transport.UsbSerialScanner
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.components.CairnIcons
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@Composable
fun ConnectScreen(
    session: RadioSessionState,
    initialTcpHost: String,
    initialTcpPort: Int,
    savedCompanions: List<SavedCompanionEntry> = emptyList(),
    activeProfileId: String = "",
    onConnectSaved: (SavedCompanionEntry) -> Unit = {},
    onConnectDemo: () -> Unit,
    onConnectBle: (BleScanDevice) -> Unit,
    onConnectUsb: (UsbSerialDeviceInfo) -> Unit,
    onConnectTcp: (String, Int) -> Unit,
    onDisconnect: () -> Unit
) {
    val context = LocalContext.current
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    val bleScanner = remember { BleScanner(context) }
    val bleDevices by bleScanner.devices.collectAsStateWithLifecycle()
    val isScanning by bleScanner.isScanning.collectAsStateWithLifecycle()

    var usbDevices by remember { mutableStateOf(UsbSerialScanner.listDevices(context)) }
    var tcpHost by remember(initialTcpHost) { mutableStateOf(initialTcpHost) }
    var tcpPort by remember(initialTcpPort) { mutableStateOf(initialTcpPort.toString()) }

    DisposableEffect(Unit) {
        onDispose { bleScanner.stopScan() }
    }

    val blePerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            bleScanner.startScan()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (session.isConnected) {
            item {
                CairnCard(
                    modifier = Modifier.fillMaxWidth(),
                    isActive = true,
                    accentOverride = c.ok
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.selfInfo?.nodeName ?: s.connected,
                                style = t.titlePage,
                                color = c.ok
                            )
                            Text(
                                text = "${session.transportType?.name ?: ""} · ${session.deviceInfo?.firmwareVersion ?: ""}",
                                style = t.monoData,
                                color = c.textSecondary
                            )
                        }
                        Button(
                            onClick = onDisconnect,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.danger,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            ),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(s.disconnectAction, style = t.body.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                    val otherCompanions = savedCompanions.filterNot { it.id == activeProfileId }
                    if (otherCompanions.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (s.disconnectAction == "Rozłącz") {
                                "Poprzednie companiony w aplikacji"
                            } else {
                                "Previous companions"
                            },
                            style = t.labelCaps,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            otherCompanions.forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(CairnRadii.sm))
                                        .background(c.surfaceAlt)
                                        .clickable { onConnectSaved(entry) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.textPrimary
                                        )
                                        Text(
                                            text = buildString {
                                                append(entry.transportType)
                                                if (entry.addressOrHost.isNotBlank()) {
                                                    append(" · ")
                                                    append(entry.addressOrHost)
                                                }
                                            },
                                            style = t.monoData,
                                            color = c.textSecondary
                                        )
                                    }
                                    Text(
                                        text = if (s.disconnectAction == "Rozłącz") "Połącz ›" else "Connect ›",
                                        style = t.monoData,
                                        color = c.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val saved = savedCompanions
            if (saved.isNotEmpty()) {
                item {
                    CairnCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (s.disconnectAction == "Rozłącz") {
                                "POPRZEDNIE COMPANIONY"
                            } else {
                                "PREVIOUS COMPANIONS"
                            },
                            style = t.labelCaps,
                            color = c.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            saved.forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(CairnRadii.sm))
                                        .background(c.surfaceAlt)
                                        .clickable { onConnectSaved(entry) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.textPrimary
                                        )
                                        Text(
                                            text = buildString {
                                                append(entry.transportType)
                                                if (entry.addressOrHost.isNotBlank()) {
                                                    append(" · ")
                                                    append(entry.addressOrHost)
                                                }
                                            },
                                            style = t.monoData,
                                            color = c.textSecondary
                                        )
                                    }
                                    Text(
                                        text = if (s.disconnectAction == "Rozłącz") "Połącz ›" else "Connect ›",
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

        // Demo mode card
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                accentOverride = c.accent,
                onClick = onConnectDemo
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = s.demoModeLabel, style = t.titleCard, color = c.accent)
                        Spacer(Modifier.height(2.dp))
                        Text(text = s.demoModeDesc, style = t.bodySmall, color = c.textSecondary)
                    }
                    Icon(CairnIcons.Radio, null, tint = c.accent, modifier = Modifier.size(22.dp))
                }
            }
        }

        // BLE section
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(CairnIcons.Bluetooth, null, tint = c.tabChats, modifier = Modifier.size(20.dp))
                        Text(text = s.bleScanTitle, style = t.titleCard, color = c.textPrimary)
                    }
                    Button(
                        onClick = {
                            if (isScanning) {
                                bleScanner.stopScan()
                            } else {
                                val missing = blePerms.any {
                                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                                }
                                if (missing) permLauncher.launch(blePerms) else bleScanner.startScan()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (isScanning) s.bleStopScan else s.bleStartScan,
                            style = t.body.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        items(bleDevices, key = { it.address }) { dev ->
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    bleScanner.stopScan()
                    onConnectBle(dev)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = dev.name, style = t.titleCard, color = c.textPrimary)
                        Text(text = dev.address, style = t.monoData, color = c.textSecondary)
                    }
                    Text(text = "${dev.rssi} dBm", style = t.monoData, color = c.accent)
                }
            }
        }

        // USB Serial section
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = s.usbSerialTitle, style = t.titleCard, color = c.textPrimary)
                    Button(
                        onClick = { usbDevices = UsbSerialScanner.listDevices(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.textPrimary),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier
                            .height(48.dp)
                            .border(c.borderWidth, c.border, RoundedCornerShape(CairnRadii.sm))
                    ) {
                        Text(s.usbRefresh, style = t.bodySmall)
                    }
                }
                if (usbDevices.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(text = s.noData, style = t.bodySmall, color = c.textDim)
                }
            }
        }

        items(usbDevices, key = { it.deviceId }) { usb ->
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onConnectUsb(usb) }
            ) {
                Text(text = usb.title, style = t.titleCard, color = c.textPrimary)
                Text(
                    text = "VID:PID ${"%04X".format(usb.vendorId)}:${"%04X".format(usb.productId)}",
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }

        // TCP / Wi-Fi section
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CairnIcons.Wifi, null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Text(text = s.tcpWifiTitle, style = t.titleCard, color = c.textPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tcpHost,
                        onValueChange = { tcpHost = it },
                        label = { Text(s.tcpHost, style = t.bodySmall) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedLabelColor = c.accent,
                            unfocusedLabelColor = c.textSecondary
                        ),
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = tcpPort,
                        onValueChange = { tcpPort = it.filter { ch -> ch.isDigit() } },
                        label = { Text(s.tcpPort, style = t.bodySmall) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedLabelColor = c.accent,
                            unfocusedLabelColor = c.textSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val p = tcpPort.toIntOrNull() ?: MeshCoreConstants.DEFAULT_TCP_PORT
                        onConnectTcp(tcpHost, p)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(s.tcpConnect, style = t.body.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
