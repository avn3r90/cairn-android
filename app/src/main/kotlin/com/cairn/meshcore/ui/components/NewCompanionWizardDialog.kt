package com.cairn.meshcore.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.ui.screens.loraPresets
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import kotlinx.coroutines.launch
import java.util.Locale

data class NewCompanionSetupConfig(
    val nodeName: String,
    val freqHz: Long?,
    val bwHz: Long?,
    val sf: Int?,
    val cr: Int?,
    val txPowerDbm: Int?,
    val pathHashMode: Int,
    val defaultScopeRegion: String,
    val lat: Double?,
    val lon: Double?
)

internal fun isValidNodeNameUtf8(name: String, maxBytes: Int = 31): Boolean {
    val trimmed = name.trim()
    return trimmed.isNotEmpty() && trimmed.toByteArray(Charsets.UTF_8).size <= maxBytes
}

@SuppressLint("MissingPermission")
private fun readLastKnownPhoneCoords(context: Context): Pair<Double, Double>? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    val best = providers
        .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
        .maxByOrNull { it.time }
        ?: return null
    return best.latitude to best.longitude
}

@Composable
fun NewCompanionWizardDialog(
    initialName: String,
    selfInfo: SelfInfo?,
    initialPathHashMode: Int,
    initialScopeRegion: String,
    isPolish: Boolean,
    onRestoreBackup: () -> Unit,
    onApplySetup: suspend (NewCompanionSetupConfig) -> Result<String>,
    onSkip: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(0) } // 0 = welcome choice, 1 = quick setup form
    var nodeName by remember(initialName) { mutableStateOf(initialName) }
    var selectedPresetIdx by remember { mutableIntStateOf(-1) } // -1 = keep current radio params
    var pathHashMode by remember(initialPathHashMode) { mutableIntStateOf(initialPathHashMode.coerceIn(0, 2)) }
    var scopeRegion by remember(initialScopeRegion) { mutableStateOf(initialScopeRegion) }
    var usePhoneGps by remember { mutableStateOf(false) }
    var capturedCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var permTick by remember { mutableIntStateOf(0) }

    val hasNotificationsPerm = remember(permTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val hasBluetoothPerm = remember(permTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || (
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            )
    }
    val hasLocationPerm = remember(permTick) {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val missingPermissions = remember(hasNotificationsPerm, hasBluetoothPerm, hasLocationPerm) {
        buildList {
            if (!hasNotificationsPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!hasBluetoothPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (!hasLocationPerm) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }
    val appPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permTick++
    }

    val locPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val coords = readLastKnownPhoneCoords(ctx)
            if (coords != null) {
                capturedCoords = coords
                usePhoneGps = true
                gpsStatus = String.format(Locale.US, "%.4f°, %.4f°", coords.first, coords.second)
            } else {
                usePhoneGps = false
                gpsStatus = if (isPolish) "Brak ostatniej pozycji GPS w telefonie" else "No last-known phone GPS fix"
            }
        } else {
            usePhoneGps = false
            gpsStatus = if (isPolish) "Brak uprawnień lokalizacji" else "Location permission denied"
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onSkip() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(CairnRadii.lg),
            color = c.surface,
            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (step == 0) {
                            if (isPolish) "Wykryto nowego companiona" else "New companion detected"
                        } else {
                            if (isPolish) "Pierwsza konfiguracja" else "Initial setup"
                        },
                        style = t.titlePage,
                        color = c.accent
                    )
                    Text(
                        text = initialName.ifBlank { "MeshCore" },
                        style = t.monoData,
                        color = c.textDim
                    )
                }

                HorizontalDivider(color = c.border)

                if (step == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isPolish) {
                                "To urządzenie łączy się z aplikacją po raz pierwszy. Utworzono dla niego oddzielny, czysty profil. Co chcesz zrobić?"
                            } else {
                                "This radio is connecting for the first time. A clean isolated profile has been created. What would you like to do?"
                            },
                            style = t.body,
                            color = c.textSecondary
                        )

                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.surfaceAlt,
                            border = BorderStroke(
                                1.dp,
                                if (missingPermissions.isEmpty()) c.ok.copy(alpha = 0.55f) else c.warn.copy(alpha = 0.75f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isPolish) "UPRAWNIENIA APLIKACJI" else "APP PERMISSIONS",
                                    style = t.labelCaps,
                                    color = if (missingPermissions.isEmpty()) c.ok else c.warn
                                )
                                WizardPermissionRow(
                                    label = if (isPolish) "Powiadomienia (wiadomości, reconnect)" else "Notifications (messages, reconnect)",
                                    granted = hasNotificationsPerm,
                                    isPolish = isPolish
                                )
                                WizardPermissionRow(
                                    label = "Bluetooth (BLE)",
                                    granted = hasBluetoothPerm,
                                    isPolish = isPolish
                                )
                                WizardPermissionRow(
                                    label = if (isPolish) "Lokalizacja (skan BLE / GPS)" else "Location (BLE scan / GPS)",
                                    granted = hasLocationPerm,
                                    isPolish = isPolish
                                )
                                if (missingPermissions.isNotEmpty()) {
                                    Button(
                                        onClick = { appPermissionsLauncher.launch(missingPermissions.toTypedArray()) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = c.warn,
                                            contentColor = c.onAccent
                                        ),
                                        shape = RoundedCornerShape(CairnRadii.sm),
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isPolish) "Nadaj brakujące uprawnienia" else "Grant missing permissions",
                                            style = t.titleCard
                                        )
                                    }
                                }
                            }
                        }

                        CairnCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentOverride = c.ok,
                            onClick = { step = 1 }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isPolish) "Skonfiguruj od zera" else "Set up from scratch",
                                    style = t.titleCard,
                                    color = c.ok
                                )
                                Text(
                                    text = if (isPolish) {
                                        "Nazwa, preset LoRa, hash ścieżki (1B/2B/3B), region i opcjonalny GPS"
                                    } else {
                                        "Name, LoRa preset, path hash (1B/2B/3B), region and optional GPS"
                                    },
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }

                        CairnCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentOverride = c.accent,
                            onClick = onRestoreBackup
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isPolish) "Przywróć z kopii zapasowej" else "Restore from backup",
                                    style = t.titleCard,
                                    color = c.accent
                                )
                                Text(
                                    text = if (isPolish) {
                                        "Import pliku JSON (klucz prywatny, radio, kanały, kontakty)"
                                    } else {
                                        "Import JSON backup (private key, radio, channels, contacts)"
                                    },
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = c.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onSkip) {
                            Text(
                                text = if (isPolish) "Pomiń (zostaw obecne)" else "Skip (keep current)",
                                color = c.textSecondary
                            )
                        }
                    }
                } else {
                    // Step 1: Compact initial setup form (no battery fields per user request)
                    val nameBytes = nodeName.trim().toByteArray(Charsets.UTF_8).size
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = nodeName,
                            onValueChange = { nodeName = it; errorMsg = null },
                            label = {
                                Text(
                                    if (isPolish) "Nazwa węzła ($nameBytes/31 B)" else "Node name ($nameBytes/31 B)",
                                    style = t.bodySmall
                                )
                            },
                            singleLine = true,
                            isError = nameBytes > 31,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.border,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedLabelColor = c.accent,
                                unfocusedLabelColor = c.textSecondary,
                                cursorColor = c.accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // LoRa Preset picker
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isPolish) "PRESET RADIA LORA" else "LORA RADIO PRESET",
                                style = t.labelCaps,
                                color = c.textSecondary
                            )
                            val curSummary = selfInfo?.let {
                                String.format(Locale.US, "%.3f MHz · SF%d", it.freqMHz, it.sf)
                            } ?: (if (isPolish) "obecne" else "current")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val keepActive = selectedPresetIdx == -1
                                Surface(
                                    shape = RoundedCornerShape(CairnRadii.sm),
                                    color = if (keepActive) c.accent.copy(alpha = 0.2f) else c.surfaceAlt,
                                    border = BorderStroke(1.dp, if (keepActive) c.accent else c.border),
                                    modifier = Modifier.clickable { selectedPresetIdx = -1 }
                                ) {
                                    Text(
                                        text = if (isPolish) "Zostaw ($curSummary)" else "Keep ($curSummary)",
                                        style = t.monoData,
                                        color = if (keepActive) c.accent else c.textPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                loraPresets.forEachIndexed { idx, preset ->
                                    val active = selectedPresetIdx == idx
                                    Surface(
                                        shape = RoundedCornerShape(CairnRadii.sm),
                                        color = if (active) c.ok.copy(alpha = 0.2f) else c.surfaceAlt,
                                        border = BorderStroke(1.dp, if (active) c.ok else c.border),
                                        modifier = Modifier.clickable { selectedPresetIdx = idx }
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = t.monoData,
                                            color = if (active) c.ok else c.textPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Path hash mode
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isPolish) "ROZMIAR HASHA ŚCIEŻKI" else "PATH HASH SIZE",
                                style = t.labelCaps,
                                color = c.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "1B", 1 to "2B", 2 to "3B").forEach { (mode, lbl) ->
                                    val active = pathHashMode == mode
                                    val tint = when (mode) {
                                        0 -> c.danger
                                        1 -> c.warn
                                        else -> c.ok
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(CairnRadii.sm),
                                        color = if (active) tint.copy(alpha = 0.2f) else c.surfaceAlt,
                                        border = BorderStroke(1.dp, if (active) tint else c.border),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { pathHashMode = mode }
                                    ) {
                                        Text(
                                            text = lbl,
                                            style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) tint else c.textPrimary,
                                            modifier = Modifier.padding(vertical = 8.dp).padding(horizontal = 12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = scopeRegion,
                            onValueChange = { scopeRegion = it },
                            label = {
                                Text(
                                    if (isPolish) "Domyślny region (opcjonalnie, np. pl-mz)" else "Default region (optional, e.g. pl-mz)",
                                    style = t.bodySmall
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.border,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedLabelColor = c.accent,
                                unfocusedLabelColor = c.textSecondary,
                                cursorColor = c.accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Optional phone GPS
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (isPolish) "Użyj lokalizacji z telefonu" else "Use phone GPS location",
                                    style = t.body,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = gpsStatus ?: (if (isPolish) "Opcjonalnie zapisze pozycję w radiu" else "Optionally saves coordinates to radio"),
                                    style = t.bodySmall,
                                    color = if (capturedCoords != null && usePhoneGps) c.ok else c.textDim
                                )
                            }
                            Switch(
                                checked = usePhoneGps,
                                onCheckedChange = { want ->
                                    if (!want) {
                                        usePhoneGps = false
                                    } else {
                                        val hasFine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        val hasCoarse = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (hasFine || hasCoarse) {
                                            val coords = readLastKnownPhoneCoords(ctx)
                                            if (coords != null) {
                                                capturedCoords = coords
                                                usePhoneGps = true
                                                gpsStatus = String.format(Locale.US, "%.4f°, %.4f°", coords.first, coords.second)
                                            } else {
                                                usePhoneGps = false
                                                gpsStatus = if (isPolish) "Brak ostatniej pozycji GPS w telefonie" else "No last-known phone GPS fix"
                                            }
                                        } else {
                                            locPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.ok)
                            )
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(text = errorMsg!!, style = t.bodySmall, color = c.danger)
                        }
                    }

                    HorizontalDivider(color = c.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { step = 0 }, enabled = !isSaving) {
                            Text(if (isPolish) "Wstecz" else "Back", color = c.textSecondary)
                        }
                        Button(
                            onClick = {
                                if (!isValidNodeNameUtf8(nodeName)) {
                                    errorMsg = if (isPolish) {
                                        "Nazwa węzła musi mieć od 1 do 31 bajtów UTF-8"
                                    } else {
                                        "Node name must be 1–31 UTF-8 bytes"
                                    }
                                    return@Button
                                }
                                val preset = loraPresets.getOrNull(selectedPresetIdx)
                                val cfg = NewCompanionSetupConfig(
                                    nodeName = nodeName.trim(),
                                    freqHz = preset?.freqMHz?.toDoubleOrNull()?.let { (it * 1_000_000.0).toLong() },
                                    bwHz = preset?.bwKHz?.toDoubleOrNull()?.let { (it * 1_000.0).toLong() },
                                    sf = preset?.sf?.toIntOrNull(),
                                    cr = preset?.cr?.toIntOrNull(),
                                    txPowerDbm = preset?.tx?.toIntOrNull(),
                                    pathHashMode = pathHashMode,
                                    defaultScopeRegion = scopeRegion.trim(),
                                    lat = if (usePhoneGps) capturedCoords?.first else null,
                                    lon = if (usePhoneGps) capturedCoords?.second else null
                                )
                                isSaving = true
                                errorMsg = null
                                scope.launch {
                                    val res = onApplySetup(cfg)
                                    isSaving = false
                                    res.onFailure { err ->
                                        errorMsg = err.message ?: (if (isPolish) "Błąd zapisu ustawień" else "Failed to save settings")
                                    }
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(CairnRadii.sm),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.ok,
                                contentColor = c.onAccent
                            )
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = c.onAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isPolish) "Zapisywanie…" else "Saving…", style = t.body)
                            } else {
                                Text(
                                    text = if (isPolish) "Zapisz w radiu" else "Save to radio",
                                    style = t.titleCard
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardPermissionRow(
    label: String,
    granted: Boolean,
    isPolish: Boolean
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
            style = t.bodySmall,
            color = c.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = if (granted) "OK" else if (isPolish) "Brak" else "Missing",
            style = t.monoData,
            color = if (granted) c.ok else c.warn,
            fontWeight = FontWeight.Bold
        )
    }
}
