package com.cairn.meshcore.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cairn.meshcore.data.local.BatterySampleEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

internal data class LoraPreset(val label: String, val freqMHz: String, val bwKHz: String, val sf: String, val cr: String, val tx: String)

internal val loraPresets = listOf(
    LoraPreset("EU 869.618 Narrow", "869.618", "62.5", "8", "5", "22"),
    LoraPreset("EU 869.525", "869.525", "250.0", "11", "5", "22"),
    LoraPreset("UK 869.525", "869.525", "62.5", "8", "8", "14"),
    LoraPreset("US 910.525", "910.525", "62.5", "7", "5", "22")
)

@Composable
fun RadioSettingsScreen(
    session: RadioSessionState,
    batteryHistory: List<BatterySampleEntity>,
    pathHashMode: Int = 0,
    isPolish: Boolean,
    onLoadConfig: () -> Unit,
    onSaveLora: (freqHz: Long, bwHz: Long, sf: Int, cr: Int, txPowerDbm: Int) -> Unit,
    onSetPathHashMode: (Int) -> Unit = {},
    onSaveIdentity: (name: String, lat: Double?, lon: Double?, manualAdd: Boolean, locPolicy: Int) -> Unit,
    onSaveAutoAdd: (flags: Int, maxHops: Int) -> Unit,
    onSaveDefaultScope: (String) -> Unit,
    onSyncClock: () -> Unit,
    onSetPin: (Long) -> Unit,
    onRunLocalCli: (String) -> Unit,
    onReboot: () -> Unit,
    onFactoryReset: () -> Unit,
    onOpenSetupWizard: () -> Unit = {},
    contactsCount: Int = 0,
    onResyncContacts: () -> Unit = {},
    autoAdvertOnConnect: Boolean = true,
    lastAutoAdvertMs: Long = 0L,
    onSetAutoAdvertOnConnect: (Boolean) -> Unit = {},
    usePhoneLocationForAdvert: Boolean = false,
    advertIntervalMinutes: Int = 0,
    advertLocationFuzzMeters: Int = 0,
    onSetAdvertLocationAndInterval: (usePhoneLoc: Boolean, intervalMinutes: Int, fuzzMeters: Int) -> Unit = { _, _, _ -> }
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val self = session.selfInfo

    LaunchedEffect(Unit) { onLoadConfig() }

    var freqMHz by remember(self) { mutableStateOf(self?.let { "%.3f".format(java.util.Locale.US, it.freqMHz) } ?: "869.618") }
    var bwKHz by remember(self) { mutableStateOf(self?.let { "%.1f".format(java.util.Locale.US, it.bwKHz) } ?: "62.5") }
    var sf by remember(self) { mutableStateOf(self?.sf?.toString() ?: "8") }
    var cr by remember(self) { mutableStateOf(self?.cr?.toString() ?: "5") }
    var txPower by remember(self) { mutableStateOf(self?.txPowerDbm?.toString() ?: "22") }

    var nodeName by remember(self) { mutableStateOf(self?.nodeName ?: "") }
    var latStr by remember(self) { mutableStateOf(self?.latitude?.toString() ?: "0.0") }
    var lonStr by remember(self) { mutableStateOf(self?.longitude?.toString() ?: "0.0") }
    var manualAdd by remember(self) { mutableStateOf((self?.manualAddContacts ?: 0) != 0) }
    var shareLoc by remember(self) { mutableStateOf((self?.advertLocPolicy ?: 0) != 0) }

    var maxHopsStr by remember(session.autoAddMaxHops) { mutableStateOf(session.autoAddMaxHops.toString()) }
    var autoAddOverwriteOldest by remember(session.autoAddFlags) {
        mutableStateOf((session.autoAddFlags and MeshCoreConstants.AUTO_ADD_OVERWRITE_OLDEST) != 0)
    }
    var autoAddChat by remember(session.autoAddFlags) {
        mutableStateOf((session.autoAddFlags and MeshCoreConstants.AUTO_ADD_CHAT) != 0)
    }
    var autoAddRepeater by remember(session.autoAddFlags) {
        mutableStateOf((session.autoAddFlags and MeshCoreConstants.AUTO_ADD_REPEATER) != 0)
    }
    var autoAddRoom by remember(session.autoAddFlags) {
        mutableStateOf((session.autoAddFlags and MeshCoreConstants.AUTO_ADD_ROOM_SERVER) != 0)
    }
    var autoAddSensor by remember(session.autoAddFlags) {
        mutableStateOf((session.autoAddFlags and MeshCoreConstants.AUTO_ADD_SENSOR) != 0)
    }
    var scopeStr by remember(session.defaultFloodScope) { mutableStateOf(session.defaultFloodScope) }
    var pinStr by remember { mutableStateOf("") }
    var localCliCmd by remember { mutableStateOf("") }
    var confirmFactoryReset by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                accentOverride = c.accent,
                onClick = onOpenSetupWizard
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isPolish) "Kreator konfiguracji" else "Setup wizard",
                            style = t.titleCard,
                            color = c.accent
                        )
                        Text(
                            text = if (isPolish) {
                                "Szybka konfiguracja nazwy, presetu LoRa, 1B/2B/3B, regionu i GPS lub import kopii"
                            } else {
                                "Quick setup for name, LoRa preset, 1B/2B/3B, region & GPS or restore backup"
                            },
                            style = t.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Text(text = "›", style = t.titlePage, color = c.accent)
                }
            }
        }
        // 1. LoRa Params
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.tabRadio) {
                Text(
                    text = if (isPolish) "PARAMETRY RADIA LoRa" else "LoRa RADIO PARAMETERS",
                    style = t.labelCaps,
                    color = c.tabRadio
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    loraPresets.forEach { p ->
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.surfaceAlt,
                            border = BorderStroke(1.dp, c.tabRadio.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .clickable {
                                    freqMHz = p.freqMHz
                                    bwKHz = p.bwKHz
                                    sf = p.sf
                                    cr = p.cr
                                    txPower = p.tx
                                }
                        ) {
                            Text(
                                text = p.label,
                                style = t.monoData,
                                color = c.tabRadio,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingField("MHz", freqMHz, { freqMHz = it }, Modifier.weight(1f))
                    SettingField("BW kHz", bwKHz, { bwKHz = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingField("SF (7-12)", sf, { sf = it }, Modifier.weight(1f))
                    SettingField("CR (5-8)", cr, { cr = it }, Modifier.weight(1f))
                    SettingField("TX dBm", txPower, { txPower = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPolish) "Rozmiar hasha ścieżki" else "Path hash size",
                        style = t.body,
                        color = c.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "1B", 1 to "2B", 2 to "3B").forEach { (mode, label) ->
                            val active = pathHashMode == mode
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = if (active) c.tabRadio.copy(alpha = 0.25f) else c.surfaceAlt,
                                border = BorderStroke(1.dp, if (active) c.tabRadio else c.border),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CairnRadii.sm))
                                    .clickable { onSetPathHashMode(mode) }
                            ) {
                                Text(
                                    text = label,
                                    style = t.monoData,
                                    color = if (active) c.tabRadio else c.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val f = ((freqMHz.replace(",", ".").toDoubleOrNull() ?: 869.618) * 1_000_000.0).toLong()
                        val b = ((bwKHz.replace(",", ".").toDoubleOrNull() ?: 62.5) * 1_000.0).toLong()
                        val s = (sf.toIntOrNull() ?: 8).coerceIn(7, 12)
                        val cRate = (cr.toIntOrNull() ?: 5).coerceIn(5, 8)
                        val maxTx = (self?.maxTxPowerDbm ?: 22).coerceAtLeast(1)
                        val tx = (txPower.toIntOrNull() ?: maxTx).coerceIn(-9, maxTx)
                        onSaveLora(f, b, s, cRate, tx)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.tabRadio, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(if (isPolish) "Zapisz parametry LoRa" else "Save LoRa params", style = t.titleCard)
                }
            }
        }

        // 2. Identity & Advert
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isPolish) "TOŻSAMOŚĆ I ROZGŁASZANIE" else "IDENTITY & ADVERT",
                    style = t.labelCaps,
                    color = c.accent
                )
                Spacer(Modifier.height(6.dp))
                SettingField(if (isPolish) "Nazwa węzła" else "Node name", nodeName, { nodeName = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingField("Lat", latStr, { latStr = it }, Modifier.weight(1f))
                    SettingField("Lon", lonStr, { lonStr = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isPolish) "Ręczne dodawanie kontaktów" else "Manual add contacts", style = t.body, color = c.textPrimary)
                    Switch(
                        checked = manualAdd,
                        onCheckedChange = { manualAdd = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isPolish) "Udostępniaj GPS w advertach" else "Share GPS in adverts", style = t.body, color = c.textPrimary)
                    Switch(
                        checked = shareLoc,
                        onCheckedChange = { shareLoc = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isPolish) "Auto advert przy połączeniu" else "Auto-advert on connect",
                            style = t.body,
                            color = c.textPrimary
                        )
                        val hint = buildString {
                            append(if (isPolish) "Maks. raz na 30 min między połączeniami" else "At most once every 30 min")
                            if (lastAutoAdvertMs > 0L) {
                                val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                append(if (isPolish) " · ost. " else " · last ")
                                append(fmt.format(java.util.Date(lastAutoAdvertMs)))
                            }
                        }
                        Text(text = hint, style = t.bodySmall, color = c.textDim)
                    }
                    Switch(
                        checked = autoAdvertOnConnect,
                        onCheckedChange = onSetAutoAdvertOnConnect,
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                val gpsPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { perms ->
                    val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (granted) {
                        onSetAdvertLocationAndInterval(true, advertIntervalMinutes, advertLocationFuzzMeters)
                    }
                }
                val ctx = LocalContext.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isPolish) "Udostępniaj GPS w advertach" else "Share phone GPS in adverts",
                            style = t.body,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (isPolish) {
                                "Aktualizuje pozycję z GPS telefonu przed advertem flood"
                            } else {
                                "Updates radio position from phone GPS before flood advert"
                            },
                            style = t.bodySmall,
                            color = c.textDim
                        )
                    }
                    Switch(
                        checked = usePhoneLocationForAdvert,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                onSetAdvertLocationAndInterval(false, advertIntervalMinutes, advertLocationFuzzMeters)
                            } else {
                                val hasGps = ContextCompat.checkSelfPermission(
                                    ctx,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED ||
                                    ContextCompat.checkSelfPermission(
                                        ctx,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                if (hasGps) {
                                    onSetAdvertLocationAndInterval(true, advertIntervalMinutes, advertLocationFuzzMeters)
                                } else {
                                    gpsPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isPolish) "Częstotliwość cyklicznego advertu" else "Periodic advert interval",
                    style = t.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                val intervalOptions = listOf(0, 15, 30, 60, 120, 240, 360)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    intervalOptions.forEach { mins ->
                        val active = advertIntervalMinutes == mins
                        val lbl = when {
                            mins == 0 -> if (isPolish) "Wył." else "Off"
                            mins < 60 -> "${mins}m"
                            else -> "${mins / 60}h"
                        }
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.xs),
                            color = if (active) c.accentSoft else c.surfaceAlt,
                            border = BorderStroke(1.dp, if (active) c.accent else c.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.xs))
                                .clickable { onSetAdvertLocationAndInterval(usePhoneLocationForAdvert, mins, advertLocationFuzzMeters) }
                        ) {
                            Text(
                                text = lbl,
                                style = t.monoData,
                                color = if (active) c.accent else c.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isPolish) {
                        "Przybliżona lokalizacja advertu (GPS telefonu)"
                    } else {
                        "Approximate advert location (phone GPS)"
                    },
                    style = t.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                val fuzzOptions = listOf(0, 50, 100, 250, 500, 1000, 2000, 3000)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fuzzOptions.forEach { meters ->
                        val active = advertLocationFuzzMeters == meters
                        val lbl = when {
                            meters == 0 -> if (isPolish) "Dokładna" else "Exact"
                            meters < 1000 -> "$meters m"
                            else -> "${meters / 1000} km"
                        }
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.xs),
                            color = if (active) c.accentSoft else c.surfaceAlt,
                            border = BorderStroke(1.dp, if (active) c.accent else c.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.xs))
                                .clickable { onSetAdvertLocationAndInterval(usePhoneLocationForAdvert, advertIntervalMinutes, meters) }
                        ) {
                            Text(
                                text = lbl,
                                style = t.monoData,
                                color = if (active) c.accent else c.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSaveIdentity(
                            nodeName.trim(),
                            latStr.replace(",", ".").toDoubleOrNull(),
                            lonStr.replace(",", ".").toDoubleOrNull(),
                            manualAdd,
                            if (shareLoc) 1 else 0
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(if (isPolish) "Zapisz tożsamość" else "Save identity", style = t.titleCard)
                }
            }
        }

        // 3. Auto-Add & Default Flood Scope
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isPolish) "AUTO-ADD I REGION FLOOD" else "AUTO-ADD & FLOOD SCOPE",
                    style = t.labelCaps,
                    color = c.tabNodes
                )
                Spacer(Modifier.height(6.dp))
                AutoAddToggleRow(
                    label = if (isPolish) "Nadpisuj najstarsze (bez ulubionych)" else "Overwrite oldest (keep favorites)",
                    checked = autoAddOverwriteOldest,
                    onCheckedChange = { autoAddOverwriteOldest = it }
                )
                AutoAddToggleRow(
                    label = if (isPolish) "Automatycznie dodawaj: Companion (Chat)" else "Auto-add: Companion (Chat)",
                    checked = autoAddChat,
                    onCheckedChange = { autoAddChat = it }
                )
                AutoAddToggleRow(
                    label = if (isPolish) "Automatycznie dodawaj: Repeater" else "Auto-add: Repeater",
                    checked = autoAddRepeater,
                    onCheckedChange = { autoAddRepeater = it }
                )
                AutoAddToggleRow(
                    label = if (isPolish) "Automatycznie dodawaj: Room Server" else "Auto-add: Room Server",
                    checked = autoAddRoom,
                    onCheckedChange = { autoAddRoom = it }
                )
                AutoAddToggleRow(
                    label = if (isPolish) "Automatycznie dodawaj: Sensor" else "Auto-add: Sensor",
                    checked = autoAddSensor,
                    onCheckedChange = { autoAddSensor = it }
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingField(
                        label = if (isPolish) "Maks. hopy (0 = brak limitu)" else "Max hops (0 = unlimited)",
                        value = maxHopsStr,
                        onValueChange = { maxHopsStr = it },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val preservedHighBits = session.autoAddFlags and (
                                MeshCoreConstants.AUTO_ADD_OVERWRITE_OLDEST or
                                    MeshCoreConstants.AUTO_ADD_CHAT or
                                    MeshCoreConstants.AUTO_ADD_REPEATER or
                                    MeshCoreConstants.AUTO_ADD_ROOM_SERVER or
                                    MeshCoreConstants.AUTO_ADD_SENSOR
                                ).inv()
                            var flags = preservedHighBits
                            if (autoAddOverwriteOldest) flags = flags or MeshCoreConstants.AUTO_ADD_OVERWRITE_OLDEST
                            if (autoAddChat) flags = flags or MeshCoreConstants.AUTO_ADD_CHAT
                            if (autoAddRepeater) flags = flags or MeshCoreConstants.AUTO_ADD_REPEATER
                            if (autoAddRoom) flags = flags or MeshCoreConstants.AUTO_ADD_ROOM_SERVER
                            if (autoAddSensor) flags = flags or MeshCoreConstants.AUTO_ADD_SENSOR
                            onSaveAutoAdd(flags, (maxHopsStr.toIntOrNull() ?: session.autoAddMaxHops).coerceIn(0, 64))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.tabNodes, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Zapisz" else "Save", style = t.titleCard)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingField(if (isPolish) "Region flood (np. #pl)" else "Flood scope", scopeStr, { scopeStr = it }, Modifier.weight(1f))
                    Button(
                        onClick = { onSaveDefaultScope(scopeStr) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.tabChats, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Ustaw" else "Set", style = t.titleCard)
                    }
                }
            }
        }

        // 4. Contacts Sync Diagnostics
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.tabNodes) {
                Text(
                    text = if (isPolish) "DIAGNOSTYKA KONTAKTÓW" else "CONTACTS DIAGNOSTICS",
                    style = t.labelCaps,
                    color = c.tabNodes
                )
                Spacer(Modifier.height(6.dp))
                val maxC = session.deviceInfo?.maxContacts?.toString() ?: "?"
                val radioC = session.radioReportedContactsCount?.toString() ?: "—"
                val recvC = session.lastSyncReceivedContactsCount?.toString() ?: "—"
                val syncSt = session.lastSyncStatus ?: "—"
                val manualLbl = when (session.selfInfo?.manualAddContacts) {
                    1 -> if (isPolish) "TAK (1)" else "YES (1)"
                    0 -> if (isPolish) "NIE (0)" else "NO (0)"
                    else -> "—"
                }
                val flagsSrc = if (session.autoAddLoadedFromRadio) {
                    "0x%02X".format(session.autoAddFlags)
                } else {
                    if (isPolish) "nie odczytano" else "not loaded"
                }
                val syncOk = syncSt == "OK"
                Text(
                    text = if (isPolish) {
                        "Radio: $radioC · Odebrano: $recvC · Room: $contactsCount / $maxC"
                    } else {
                        "Radio: $radioC · Received: $recvC · Room: $contactsCount / $maxC"
                    },
                    style = t.monoData,
                    color = c.textPrimary
                )
                Text(
                    text = if (isPolish) "Status syncu: $syncSt" else "Sync status: $syncSt",
                    style = t.monoData,
                    color = if (syncOk) c.ok else c.warn
                )
                Text(
                    text = "manualAdd: $manualLbl · autoAdd: $flagsSrc · maxHops: ${session.autoAddMaxHops}",
                    style = t.monoData,
                    color = c.textSecondary
                )
                Text(
                    text = "PushAdv: ${session.pushAdvertCount} · NewAdv: ${session.pushNewAdvertCount} · Full: ${session.pushContactsFullCount}",
                    style = t.monoData,
                    color = if (session.pushContactsFullCount > 0) c.danger else c.textSecondary
                )
                if (session.bleMtu != null) {
                    val mtuTooSmall = session.bleMtu < 151
                    Text(
                        text = if (isPolish) {
                            "BLE MTU: ${session.bleMtu} B" + if (mtuTooSmall) " (za małe dla ramki 148 B!)" else ""
                        } else {
                            "BLE MTU: ${session.bleMtu} B" + if (mtuTooSmall) " (too small for 148 B frame!)" else ""
                        },
                        style = t.monoData,
                        color = if (mtuTooSmall) c.danger else c.textSecondary
                    )
                }
                if (session.getContactErrorsCount > 0 || session.lastGetContactError != null) {
                    Text(
                        text = if (isPolish) {
                            "Błędy getContact: ${session.getContactErrorsCount} (${session.lastGetContactError ?: "—"})"
                        } else {
                            "getContact errors: ${session.getContactErrorsCount} (${session.lastGetContactError ?: "—"})"
                        },
                        style = t.monoData,
                        color = c.warn
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onResyncContacts,
                    enabled = session.isConnected && !session.isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.tabNodes),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(
                        text = if (isPolish) "Synchronizuj kontakty teraz" else "Resync contacts now",
                        style = t.titleCard
                    )
                }
            }
        }

        // 5. Battery & Storage Diagnostics
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.ok) {
                Text(
                    text = if (isPolish) "BATERIA I PAMIĘĆ RADIA" else "BATTERY & STORAGE",
                    style = t.labelCaps,
                    color = c.ok
                )
                Spacer(Modifier.height(4.dp))
                val battText = session.battery?.let {
                    "${it.batteryMillivolts} mV (${session.batteryPercent ?: 0}%) · Flash: ${it.storageUsedKb}/${it.storageTotalKb} KB"
                } ?: "—"
                Text(text = battText, style = t.monoData, color = c.textPrimary)
                if (batteryHistory.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = batteryHistory.take(6).joinToString(" · ") { "${it.percent}%" },
                        style = t.monoData,
                        color = c.textSecondary
                    )
                }
            }
        }

        // 5. Device Clock, PIN, Local CLI, Reboot, Factory Reset
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.danger) {
                Text(
                    text = if (isPolish) "URZĄDZENIE, PIN I CLI" else "DEVICE, PIN & CLI",
                    style = t.labelCaps,
                    color = c.warn
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onSyncClock,
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(if (isPolish) "Synchronizuj zegar radia z telefonem" else "Sync radio clock", style = t.titleCard)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingField("PIN BLE (6 cyfr)", pinStr, { pinStr = it }, Modifier.weight(1f))
                    Button(
                        onClick = { pinStr.toLongOrNull()?.let { onSetPin(it) } },
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.warn),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("PIN", style = t.titleCard)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingField("Lokalne CLI (np. ver, board)", localCliCmd, { localCliCmd = it }, Modifier.weight(1f))
                    Button(
                        onClick = { if (localCliCmd.isNotBlank()) onRunLocalCli(localCliCmd) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Run", style = t.titleCard)
                    }
                }
                session.localCliReply?.let { reply ->
                    Spacer(Modifier.height(6.dp))
                    Text(text = "> $reply", style = t.monoData, color = c.ok)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onReboot,
                        colors = ButtonDefaults.buttonColors(containerColor = c.warn, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text(if (isPolish) "Restart radia" else "Reboot", style = t.titleCard)
                    }
                    Button(
                        onClick = { confirmFactoryReset = true },
                        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text(if (isPolish) "Reset fabr." else "Factory reset", style = t.titleCard)
                    }
                }
            }
        }
    }

    if (confirmFactoryReset) {
        AlertDialog(
            onDismissRequest = { confirmFactoryReset = false },
            containerColor = c.surface,
            title = { Text(if (isPolish) "Reset fabryczny radia?" else "Factory reset?", color = c.danger) },
            text = {
                Text(
                    if (isPolish) "Spowoduje to usunięcie konfiguracji, kontaktów i kanałów z pamięci radia."
                    else "This erases radio config, contacts and channels.",
                    color = c.textPrimary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmFactoryReset = false
                    onFactoryReset()
                }) { Text(if (isPolish) "Resetuj" else "Reset", color = c.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFactoryReset = false }) {
                    Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = t.bodySmall) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.border,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary
        ),
        modifier = modifier
    )
}

@Composable
private fun AutoAddToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = t.body,
            color = c.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.tabNodes)
        )
    }
}
