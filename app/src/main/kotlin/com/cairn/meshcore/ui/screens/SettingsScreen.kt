package com.cairn.meshcore.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.backup.BackupCodec
import com.cairn.meshcore.data.backup.BackupItemKind
import com.cairn.meshcore.data.backup.ParsedBackup
import com.cairn.meshcore.data.local.AppPreferences
import com.cairn.meshcore.data.local.ContactEntity
import kotlinx.coroutines.launch
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.components.CairnIcons
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnMessageFont
import com.cairn.meshcore.ui.theme.CairnPalettes
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.CairnThemeId
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@Composable
fun SettingsScreen(
    isWideScreen: Boolean,
    session: RadioSessionState,
    prefs: AppPreferences,
    onOpenConnect: () -> Unit,
    onOpenRadioSettings: () -> Unit,
    onOpenRegions: () -> Unit = {},
    onOpenThemes: () -> Unit,
    onSelectHomeLayout: (String) -> Unit = {},
    onToggleLanguage: (String) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit = {},
    onToggleLocalContactArchive: (Boolean) -> Unit = {},
    onToggleAutoRetry: (Boolean) -> Unit,
    onToggleAutoSyncClock: (Boolean) -> Unit = {},
    onToggleNotifyDm: (Boolean) -> Unit = {},
    onToggleNotifyChannel: (Boolean) -> Unit = {},
    onToggleNotifyMentions: (Boolean) -> Unit = {},
    onToggleNotifyAdverts: (Boolean) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    blockedContacts: List<ContactEntity> = emptyList(),
    onUnblockContact: (ContactEntity) -> Unit = {},
    onSaveSpamFilterConfig: (enabled: Boolean, blockDuplicates: Boolean, blockLinks: Boolean, keywordsRaw: String) -> Unit = { _, _, _, _ -> },
    onSaveBatteryConfig: (type: String, capacityMah: Int, notifyLow: Boolean, thresholdPct: Int) -> Unit = { _, _, _, _ -> },
    onSaveObserverConfig: (primaryUrl: String, fallbackEnabled: Boolean, fallbackUrl: String) -> Unit = { _, _, _ -> },
    onSaveMessageTypography: (fontId: String, fontSizeSp: Int) -> Unit = { _, _ -> },
    onOpenUpdates: () -> Unit = {},
    onExportBackup: suspend (Set<BackupItemKind>, String) -> String? = { _, _ -> null },
    onRestoreBackup: suspend (ParsedBackup, Set<BackupItemKind>) -> Boolean = { _, _ -> false }
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val isPolish = prefs.languageTag.startsWith("pl")
    val nextLang = if (isPolish) "en" else "pl"
    var showBatteryDialog by remember { mutableStateOf(false) }
    var showObserverDialog by remember { mutableStateOf(false) }
    var showMessageFontDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showSpamDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showHomeLayoutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val profileLabel = if (prefs.activeProfileId.isNotEmpty()) {
                val name = prefs.activeProfileName.ifBlank { "Companion" }
                if (isPolish) "PROFIL: $name (${prefs.activeProfileId.take(8).uppercase()})" else "PROFILE: $name (${prefs.activeProfileId.take(8).uppercase()})"
            } else {
                if (isPolish) "POŁĄCZENIE I RADIO" else "CONNECTION & RADIO"
            }
            Text(
                text = profileLabel,
                style = t.labelCaps,
                color = if (prefs.activeProfileId.isNotEmpty()) c.accent else c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Bluetooth,
                iconTint = c.tabChats,
                title = s.settingsConnect,
                subtitle = if (session.isConnected) "${s.connected} (${session.transportType?.name})" else s.disconnected,
                subtitleColor = if (session.isConnected) c.ok else c.textSecondary,
                onClick = onOpenConnect
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Radio,
                iconTint = c.tabRadio,
                title = s.settingsLora,
                subtitle = session.selfInfo?.let { "${"%.3f".format(it.freqMHz)} MHz · SF${it.sf}" } ?: s.noData,
                subtitleColor = c.textSecondary,
                onClick = onOpenRadioSettings
            )
        }

        item {
            val savedCount = prefs.savedRegionsRaw.split("\n").count { it.isNotBlank() }
            val defTxt = prefs.defaultFloodScope.ifBlank { if (isPolish) "brak domyślnego" else "none" }
            SettingsMenuRow(
                icon = CairnIcons.MapGps,
                iconTint = c.tabChats,
                title = if (isPolish) "Regiony (Flood Scope)" else "Regions (Flood Scope)",
                subtitle = if (isPolish) "Domyślny: $defTxt · Zapisanych: $savedCount" else "Default: $defTxt · Saved: $savedCount",
                subtitleColor = c.accent,
                onClick = onOpenRegions
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "WYGLĄD I JĘZYK" else "APPEARANCE & LANGUAGE",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            val activeLayout = com.cairn.meshcore.ui.theme.HomeLayoutStyle.fromId(prefs.homeLayoutStyle)
            SettingsMenuRow(
                icon = CairnIcons.Home,
                iconTint = c.tabHome,
                title = if (isPolish) "Układ ekranu głównego" else "Home screen layout",
                subtitle = if (isPolish) activeLayout.displayNamePl else activeLayout.displayNameEn,
                subtitleColor = c.accent,
                onClick = { showHomeLayoutDialog = true }
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Palette,
                iconTint = c.tabNodes,
                title = s.settingsAppearance,
                subtitle = c.themeId.displayName,
                subtitleColor = c.accent,
                onClick = onOpenThemes
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Globe,
                iconTint = c.textPrimary,
                title = s.languageTitle,
                subtitle = if (isPolish) "Polski (PL)" else "English (EN)",
                subtitleColor = c.accent,
                onClick = { onToggleLanguage(nextLang) }
            )
        }

        item {
            val activeFont = CairnMessageFont.fromId(prefs.messageFontId)
            SettingsMenuRow(
                icon = CairnIcons.Chat,
                iconTint = c.tabChats,
                title = if (isPolish) "Czcionka wiadomości" else "Message font",
                subtitle = "${activeFont.displayName} · ${prefs.messageFontSizeSp} sp",
                subtitleColor = c.accent,
                onClick = { showMessageFontDialog = true }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "ZACHOWANIE I POWIADOMIENIA" else "BEHAVIOR & NOTIFICATIONS",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Refresh,
                iconTint = c.tabChats,
                title = s.autoReconnectTitle,
                checked = prefs.autoReconnect,
                onCheckedChange = onToggleAutoReconnect
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Radio,
                iconTint = c.ok,
                title = s.backgroundServiceTitle,
                checked = prefs.backgroundServiceEnabled,
                onCheckedChange = onToggleBackgroundService
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Screen,
                iconTint = c.accent,
                title = if (isPolish) "Nie wygaszaj ekranu" else "Keep screen on",
                checked = prefs.keepScreenOn,
                onCheckedChange = onToggleKeepScreenOn
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Refresh,
                iconTint = c.warn,
                title = if (isPolish) "Auto-ponawianie (3× trasa · 2× flood)" else "Auto-retry (3× path · 2× flood)",
                checked = prefs.autoRetryEnabled,
                onCheckedChange = onToggleAutoRetry
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Clock,
                iconTint = c.tabNodes,
                title = if (isPolish) "Auto-synchronizacja zegara radia" else "Auto-sync radio clock",
                checked = prefs.autoSyncClock,
                onCheckedChange = onToggleAutoSyncClock
            )
        }

        item {
            val enabledCount = listOf(
                prefs.notifyDm,
                prefs.notifyChannel,
                prefs.notifyMentions,
                prefs.notifyReconnectMessages,
                prefs.notifyAdverts,
                prefs.notifyLowBattery,
                prefs.autoUpdateEnabled
            ).count { it }
            SettingsMenuRow(
                icon = CairnIcons.Bell,
                iconTint = c.accent,
                title = if (isPolish) "Powiadomienia" else "Notifications",
                subtitle = if (isPolish) {
                    "Włączone: $enabledCount/7 · wiadomości, reconnect, bateria, aktualizacje"
                } else {
                    "Enabled: $enabledCount/7 · messages, reconnect, battery, updates"
                },
                subtitleColor = c.accent,
                onClick = onOpenNotifications
            )
        }

        item {
            val spamState = if (prefs.spamFilterEnabled) {
                if (isPolish) "Wł." else "On"
            } else {
                if (isPolish) "Wył." else "Off"
            }
            SettingsMenuRow(
                icon = CairnIcons.Shield,
                iconTint = c.warn,
                title = if (isPolish) "Filtr spamu i blokady" else "Spam filter & blocked",
                subtitle = if (isPolish) {
                    "$spamState · zablokowanych: ${blockedContacts.size}"
                } else {
                    "$spamState · blocked: ${blockedContacts.size}"
                },
                subtitleColor = if (prefs.spamFilterEnabled || blockedContacts.isNotEmpty()) c.warn else c.textSecondary,
                onClick = { showSpamDialog = true }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "ZASILANIE, DANE I SIEĆ" else "POWER, DATA & NETWORK",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            val typeLabel = when (prefs.batteryType) {
                "LIFEPO4" -> "LiFePO4"
                "LION_HV" -> "LiHV"
                else -> "Li-Ion/Li-Po"
            }
            val alertLabel = if (prefs.notifyLowBattery) "alert ≤${prefs.lowBatteryThresholdPct}%" else (if (isPolish) "alert wył." else "alert off")
            SettingsMenuRow(
                icon = CairnIcons.Power,
                iconTint = c.ok,
                title = if (isPolish) "Akumulator i alert baterii" else "Battery & low-battery alert",
                subtitle = "$typeLabel · ${prefs.batteryCapacityMah} mAh · $alertLabel",
                subtitleColor = c.ok,
                onClick = { showBatteryDialog = true }
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Backup,
                iconTint = c.accent,
                title = if (isPolish) "Kopia zapasowa (Backup)" else "Backup & Restore",
                subtitle = if (isPolish) {
                    "Eksport i przywracanie (format MeshCore JSON)"
                } else {
                    "Export & restore (MeshCore JSON format)"
                },
                subtitleColor = c.accent,
                onClick = { showBackupDialog = true }
            )
        }

        item {
            SettingsToggleRow(
                icon = CairnIcons.Nodes,
                iconTint = c.tabNodes,
                title = if (isPolish) "Lokalne archiwum kontaktów (30 dni)" else "Local contact archive (30 days)",
                checked = prefs.localContactArchiveEnabled,
                onCheckedChange = onToggleLocalContactArchive
            )
        }

        item {
            val primaryHost = prefs.observerApiUrl
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
                .ifBlank { "mapa.routemeshcore.com" }
            val fallbackState = if (prefs.litescopeFallbackEnabled && prefs.litescopeFallbackUrl.isNotBlank()) {
                if (isPolish) "liteScope: wł." else "liteScope: on"
            } else {
                if (isPolish) "liteScope: wył." else "liteScope: off"
            }
            SettingsMenuRow(
                icon = CairnIcons.MapGps,
                iconTint = c.accent,
                title = if (isPolish) "Źródła observerów" else "Observer sources",
                subtitle = "$primaryHost · $fallbackState",
                subtitleColor = c.accent,
                onClick = { showObserverDialog = true }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "O APLIKACJI" else "ABOUT",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            val updSub = if (prefs.autoUpdateEnabled) {
                if (isPolish) {
                    "v${com.cairn.meshcore.BuildConfig.VERSION_NAME} · auto co ${prefs.autoUpdateIntervalHours}h"
                } else {
                    "v${com.cairn.meshcore.BuildConfig.VERSION_NAME} · auto every ${prefs.autoUpdateIntervalHours}h"
                }
            } else {
                if (isPolish) {
                    "v${com.cairn.meshcore.BuildConfig.VERSION_NAME} · auto wył."
                } else {
                    "v${com.cairn.meshcore.BuildConfig.VERSION_NAME} · auto off"
                }
            }
            SettingsMenuRow(
                icon = CairnIcons.Refresh,
                iconTint = c.ok,
                title = if (isPolish) "Aktualizacje (GitHub)" else "Updates (GitHub)",
                subtitle = updSub,
                subtitleColor = c.ok,
                onClick = onOpenUpdates
            )
        }

        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            SettingsMenuRow(
                icon = CairnIcons.Mail,
                iconTint = c.accent,
                title = if (isPolish) "Kontakt" else "Contact",
                subtitle = "fi9o@duck.com",
                subtitleColor = c.accent,
                onClick = {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_SENDTO,
                        android.net.Uri.parse("mailto:fi9o@duck.com")
                    )
                    runCatching { ctx.startActivity(intent) }
                }
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Document,
                iconTint = c.textSecondary,
                title = s.licensesTitle,
                subtitle = if (isPolish) "13 bibliotek i czcionek · kliknij, aby zobaczyć" else "13 libraries & fonts · tap to view",
                subtitleColor = c.textSecondary,
                onClick = { showLicensesDialog = true }
            )
        }
    }

    if (showHomeLayoutDialog) {
        val activeLayout = com.cairn.meshcore.ui.theme.HomeLayoutStyle.fromId(prefs.homeLayoutStyle)
        AlertDialog(
            onDismissRequest = { showHomeLayoutDialog = false },
            containerColor = c.surface,
            title = {
                Text(
                    text = if (isPolish) "Układ ekranu głównego" else "Home screen layout",
                    style = t.titlePage,
                    color = c.accent
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.cairn.meshcore.ui.theme.HomeLayoutStyle.entries.forEach { layout ->
                        val selected = layout == activeLayout
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = if (selected) c.accentSoft else c.surfaceAlt,
                            border = BorderStroke(1.5.dp, if (selected) c.accent else c.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .clickable {
                                    onSelectHomeLayout(layout.id)
                                    showHomeLayoutDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isPolish) layout.displayNamePl else layout.displayNameEn,
                                    style = t.titleCard,
                                    color = if (selected) c.accent else c.textPrimary
                                )
                                Text(
                                    text = if (isPolish) layout.descPl else layout.descEn,
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHomeLayoutDialog = false }) {
                    Text(if (isPolish) "Zamknij" else "Close", color = c.accent)
                }
            }
        )
    }

    if (showLicensesDialog) {
        LicensesAndSourcesDialog(
            title = s.licensesTitle,
            isPolish = isPolish,
            onDismiss = { showLicensesDialog = false }
        )
    }

    if (showBatteryDialog) {
        BatterySettingsDialog(
            prefs = prefs,
            isPolish = isPolish,
            onDismiss = { showBatteryDialog = false },
            onSave = { bType, cap, notifyLow, thr ->
                onSaveBatteryConfig(bType, cap, notifyLow, thr)
                showBatteryDialog = false
            }
        )
    }

    if (showObserverDialog) {
        ObserverSettingsDialog(
            prefs = prefs,
            isPolish = isPolish,
            onDismiss = { showObserverDialog = false },
            onSave = { primaryUrl, fallbackEnabled, fallbackUrl ->
                onSaveObserverConfig(primaryUrl, fallbackEnabled, fallbackUrl)
                showObserverDialog = false
            }
        )
    }

    if (showMessageFontDialog) {
        MessageFontSettingsDialog(
            prefs = prefs,
            isPolish = isPolish,
            onDismiss = { showMessageFontDialog = false },
            onSave = { fontId, fontSizeSp ->
                onSaveMessageTypography(fontId, fontSizeSp)
                showMessageFontDialog = false
            }
        )
    }

    if (showSpamDialog) {
        SpamFilterSettingsDialog(
            prefs = prefs,
            blockedContacts = blockedContacts,
            isPolish = isPolish,
            onUnblock = onUnblockContact,
            onDismiss = { showSpamDialog = false },
            onSave = { en, dup, links, kw ->
                onSaveSpamFilterConfig(en, dup, links, kw)
                showSpamDialog = false
            }
        )
    }

    if (showBackupDialog) {
        BackupDialog(
            isConnected = session.isConnected,
            isPolish = isPolish,
            onDismiss = { showBackupDialog = false },
            onExportBackup = onExportBackup,
            onRestoreBackup = onRestoreBackup
        )
    }
}

@Composable
internal fun BackupDialog(
    isConnected: Boolean,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onExportBackup: suspend (Set<BackupItemKind>, String) -> String?,
    onRestoreBackup: suspend (ParsedBackup, Set<BackupItemKind>) -> Boolean
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedExportKinds by remember { mutableStateOf(BackupItemKind.entries.toSet()) }
    var exportPassword by remember { mutableStateOf("") }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    var importRaw by remember { mutableStateOf<String?>(null) }
    var importEncrypted by remember { mutableStateOf(false) }
    var importPassword by remember { mutableStateOf("") }
    var parsedImport by remember { mutableStateOf<ParsedBackup?>(null) }
    var selectedRestoreKinds by remember { mutableStateOf<Set<BackupItemKind>>(emptySet()) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                statusText = if (isPolish) "Zapisano kopię zapasową" else "Backup saved"
                isError = false
            }.onFailure { err ->
                statusText = err.message ?: "Export error"
                isError = true
            }
        }
        pendingExportJson = null
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
                    ?: error("Cannot read file")
            }.onSuccess { raw ->
                importRaw = raw
                importEncrypted = BackupCodec.isEncryptedBackup(raw)
                importPassword = ""
                if (importEncrypted) {
                    parsedImport = null
                    statusText = if (isPolish) "Plik zaszyfrowany — podaj hasło" else "Encrypted file — enter password"
                    isError = false
                } else {
                    runCatching { BackupCodec.parseBackup(raw) }
                        .onSuccess { parsed ->
                            parsedImport = parsed
                            selectedRestoreKinds = parsed.availableKinds
                            statusText = null
                            isError = false
                        }
                        .onFailure { err ->
                            parsedImport = null
                            statusText = err.message ?: "Invalid backup"
                            isError = true
                        }
                }
            }.onFailure { err ->
                statusText = err.message ?: "Read error"
                isError = true
            }
        }
    }

    fun kindLabel(kind: BackupItemKind): String = when (kind) {
        BackupItemKind.IDENTITY_AND_KEY -> if (isPolish) "Tożsamość i klucz prywatny" else "Identity & private key"
        BackupItemKind.RADIO_SETTINGS -> if (isPolish) "Ustawienia radia LoRa" else "LoRa radio settings"
        BackupItemKind.LOCATION -> if (isPolish) "Pozycja GPS" else "GPS location"
        BackupItemKind.CHANNELS -> if (isPolish) "Kanały" else "Channels"
        BackupItemKind.CONTACTS -> if (isPolish) "Kontakty" else "Contacts"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Kopia zapasowa (MeshCore)" else "MeshCore Backup",
                style = t.titleCard,
                color = c.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parsedImport == null && !importEncrypted) {
                    Text(
                        text = if (isPolish) {
                            "Bez hasła: oficjalny format MeshCore JSON. Z hasłem: szyfrowany format meshcore-open (AES-256-GCM)."
                        } else {
                            "No password: official MeshCore JSON. With password: encrypted meshcore-open (AES-256-GCM)."
                        },
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                    BackupItemKind.entries.forEach { kind ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedExportKinds = if (kind in selectedExportKinds) {
                                        selectedExportKinds - kind
                                    } else {
                                        selectedExportKinds + kind
                                    }
                                }
                        ) {
                            Checkbox(
                                checked = kind in selectedExportKinds,
                                onCheckedChange = { checked ->
                                    selectedExportKinds = if (checked) {
                                        selectedExportKinds + kind
                                    } else {
                                        selectedExportKinds - kind
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = c.accent)
                            )
                            Text(kindLabel(kind), style = t.bodySmall, color = c.textPrimary)
                        }
                    }
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text(if (isPolish) "Hasło (opcjonalne)" else "Password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val json = onExportBackup(selectedExportKinds, exportPassword)
                                    if (json != null) {
                                        pendingExportJson = json
                                        saveLauncher.launch("corefield-backup.json")
                                    } else {
                                        statusText = if (isPolish) "Brak połączonego radia" else "Radio not connected"
                                        isError = true
                                    }
                                }
                            },
                            enabled = isConnected && selectedExportKinds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isPolish) "Eksportuj" else "Export")
                        }
                        Button(
                            onClick = { openLauncher.launch(arrayOf("application/json", "*/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.textPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isPolish) "Wczytaj plik" else "Open file")
                        }
                    }
                } else if (importEncrypted && parsedImport == null) {
                    OutlinedTextField(
                        value = importPassword,
                        onValueChange = { importPassword = it },
                        label = { Text(if (isPolish) "Hasło kopii" else "Backup password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val raw = importRaw ?: return@Button
                            runCatching { BackupCodec.parseBackup(raw, importPassword) }
                                .onSuccess { parsed ->
                                    parsedImport = parsed
                                    selectedRestoreKinds = parsed.availableKinds
                                    statusText = null
                                    isError = false
                                }
                                .onFailure { err ->
                                    statusText = err.message ?: "Wrong password"
                                    isError = true
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isPolish) "Odszyfruj" else "Decrypt")
                    }
                } else {
                    val parsed = parsedImport!!
                    Text(
                        text = buildString {
                            append(if (parsed.isOfficialFormat) "Format: MeshCore JSON" else "Format: meshcore-open")
                            parsed.nodeName?.let { append(" · $it") }
                            append("\nKanały: ${parsed.channels.size} · Kontakty: ${parsed.contacts.size}")
                        },
                        style = t.monoData,
                        color = c.accent
                    )
                    parsed.availableKinds.forEach { kind ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedRestoreKinds = if (kind in selectedRestoreKinds) {
                                        selectedRestoreKinds - kind
                                    } else {
                                        selectedRestoreKinds + kind
                                    }
                                }
                        ) {
                            Checkbox(
                                checked = kind in selectedRestoreKinds,
                                onCheckedChange = { checked ->
                                    selectedRestoreKinds = if (checked) {
                                        selectedRestoreKinds + kind
                                    } else {
                                        selectedRestoreKinds - kind
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = c.accent)
                            )
                            Text(kindLabel(kind), style = t.bodySmall, color = c.textPrimary)
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = onRestoreBackup(parsed, selectedRestoreKinds)
                                if (ok) onDismiss()
                            }
                        },
                        enabled = isConnected && selectedRestoreKinds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = c.ok, contentColor = c.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isPolish) "Przywróć do radia" else "Restore to radio")
                    }
                }

                statusText?.let { msg ->
                    Text(
                        text = msg,
                        style = t.bodySmall,
                        color = if (isError) c.danger else c.ok
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Zamknij" else "Close", color = c.textSecondary)
            }
        }
    )
}

@Composable
private fun SettingsMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
    subtitleColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = t.titleCard, color = c.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, style = t.monoData, color = subtitleColor)
                }
            }
            Text(text = "›", style = t.titlePage, color = c.textSecondary)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    CairnCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
                Text(text = title, style = t.titleCard, color = c.textPrimary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
            )
        }
    }
}

@Composable
private fun LicensesAndSourcesDialog(
    title: String,
    isPolish: Boolean,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val sources = remember {
        listOf(
            Triple("MeshCore", "MIT", "https://github.com/meshcore-dev/MeshCore"),
            Triple("CAIRN UI Design", "MIT", "https://github.com/cvhviz/CAIRN"),
            Triple("Jetpack Compose, Room, DataStore, WorkManager", "Apache 2.0", "https://developer.android.com/jetpack"),
            Triple("Kotlin & Coroutines", "Apache 2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
            Triple("osmdroid", "Apache 2.0", "https://github.com/osmdroid/osmdroid"),
            Triple("usb-serial-for-android", "MIT", "https://github.com/mik3y/usb-serial-for-android"),
            Triple("ZXing & zxing-android-embedded", "Apache 2.0", "https://github.com/journeyapps/zxing-android-embedded"),
            Triple("Montserrat", "SIL OFL 1.1", "https://github.com/JulietaUla/Montserrat"),
            Triple("JetBrains Mono", "SIL OFL 1.1", "https://github.com/JetBrains/JetBrainsMono"),
            Triple("Inter", "SIL OFL 1.1", "https://github.com/rsms/inter"),
            Triple("Atkinson Hyperlegible", "SIL OFL 1.1", "https://brailleinstitute.org/freefont"),
            Triple("Fira Sans", "SIL OFL 1.1", "https://github.com/bBoxType/FiraSans"),
            Triple("IBM Plex Sans & Mono", "SIL OFL 1.1", "https://github.com/IBM/plex")
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(text = title, style = t.titlePage, color = c.accent) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sources.forEach { (name, license, url) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(url)
                                )
                                runCatching { ctx.startActivity(intent) }
                            }
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(text = name, style = t.bodySmall, color = c.accent)
                            Text(text = url, style = t.monoData, color = c.textDim)
                        }
                        Text(text = license, style = t.monoData, color = c.textSecondary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Zamknij" else "Close", color = c.accent)
            }
        }
    )
}

@Composable
fun ThemePickerScreen(
    isWideScreen: Boolean,
    selectedThemeId: CairnThemeId,
    isPolish: Boolean,
    onSelectTheme: (CairnThemeId) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val cols = if (isWideScreen) 3 else 2

    LazyVerticalGrid(
        columns = GridCells.Fixed(cols),
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(CairnThemeId.entries, key = { it.id }) { themeId ->
            val palette = CairnPalettes.forId(themeId)
            val isSelected = themeId == selectedThemeId
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clickable { onSelectTheme(themeId) },
                shape = RoundedCornerShape(CairnRadii.md),
                color = palette.surface,
                border = BorderStroke(
                    width = if (isSelected) 2.5.dp else palette.borderWidth,
                    color = if (isSelected) palette.accent else palette.border
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = themeId.displayName,
                            style = t.titleCard,
                            color = palette.textPrimary
                        )
                        if (isSelected) {
                            Text(text = "✓", style = t.titleCard, color = palette.accent)
                        }
                    }
                    Text(
                        text = if (isPolish) themeId.subtitlePl else themeId.subtitleEn,
                        style = t.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun BatterySettingsDialog(
    prefs: AppPreferences,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onSave: (type: String, capacityMah: Int, notifyLow: Boolean, thresholdPct: Int) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var bType by remember(prefs.batteryType) { mutableStateOf(prefs.batteryType) }
    var capStr by remember(prefs.batteryCapacityMah) { mutableStateOf(prefs.batteryCapacityMah.toString()) }
    var notifyLow by remember(prefs.notifyLowBattery) { mutableStateOf(prefs.notifyLowBattery) }
    var threshStr by remember(prefs.lowBatteryThresholdPct) { mutableStateOf(prefs.lowBatteryThresholdPct.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Ustawienia akumulatora" else "Battery settings",
                style = t.titlePage,
                color = c.ok
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isPolish) "Typ ogniwa" else "Cell chemistry",
                    style = t.labelCaps,
                    color = c.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LION" to "Li-Ion", "LIFEPO4" to "LiFePO4", "LION_HV" to "LiHV").forEach { (id, lbl) ->
                        val active = bType == id
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = if (active) c.ok.copy(alpha = 0.22f) else c.surfaceAlt,
                            border = BorderStroke(1.dp, if (active) c.ok else c.border),
                            modifier = Modifier.clickable { bType = id }
                        ) {
                            Text(
                                text = lbl,
                                style = t.monoData,
                                color = if (active) c.ok else c.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = capStr,
                    onValueChange = { capStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text(if (isPolish) "Pojemność (mAh)" else "Capacity (mAh)", style = t.bodySmall) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.ok,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedLabelColor = c.ok,
                        unfocusedLabelColor = c.textSecondary,
                        cursorColor = c.ok
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = threshStr,
                    onValueChange = { threshStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text(if (isPolish) "Próg powiadomienia (%)" else "Alert threshold (%)", style = t.bodySmall) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.ok,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedLabelColor = c.ok,
                        unfocusedLabelColor = c.textSecondary,
                        cursorColor = c.ok
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPolish) "Powiadom o niskiej baterii" else "Low-battery alert",
                        style = t.body,
                        color = c.textPrimary
                    )
                    Switch(
                        checked = notifyLow,
                        onCheckedChange = { notifyLow = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.ok)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cap = (capStr.toIntOrNull() ?: 2000).coerceIn(100, 50000)
                val thr = (threshStr.toIntOrNull() ?: 15).coerceIn(5, 50)
                onSave(bType, cap, notifyLow, thr)
            }) {
                Text(if (isPolish) "Zapisz" else "Save", color = c.ok)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
            }
        }
    )
}


@Composable
fun MessageFontSettingsDialog(
    prefs: AppPreferences,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onSave: (fontId: String, fontSizeSp: Int) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var selectedFontId by remember(prefs.messageFontId) { mutableStateOf(prefs.messageFontId) }
    var selectedSize by remember(prefs.messageFontSizeSp) {
        mutableStateOf(
            prefs.messageFontSizeSp.coerceIn(
                CairnMessageFont.MIN_SIZE_SP,
                CairnMessageFont.MAX_SIZE_SP
            )
        )
    }
    val activeFont = CairnMessageFont.fromId(selectedFontId)
    val previewWeight = if (activeFont == CairnMessageFont.MONTSERRAT) FontWeight.Medium else FontWeight.Normal

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Czcionka wiadomości" else "Message font",
                style = t.titlePage,
                color = c.accent
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live preview
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(CairnRadii.md),
                    color = c.surfaceAlt,
                    border = BorderStroke(1.dp, c.accent.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isPolish) "PODGLĄD WIADOMOŚCI" else "MESSAGE PREVIEW",
                            style = t.labelCaps,
                            color = c.textDim
                        )
                        Text(
                            text = if (isPolish) {
                                "Zażółć gęślą jaźń — 0h, #waw, @[Bartek] test 123"
                            } else {
                                "Quick brown fox — direct, #test, @[Alex] msg 123"
                            },
                            fontFamily = activeFont.fontFamily(),
                            fontWeight = previewWeight,
                            fontSize = selectedSize.sp,
                            lineHeight = (selectedSize * 1.38f).sp,
                            color = c.textPrimary
                        )
                    }
                }

                // Size control
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPolish) "ROZMIAR" else "SIZE",
                            style = t.labelCaps,
                            color = c.textSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = c.surfaceAlt,
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier.clickable {
                                    selectedSize = (selectedSize - 1).coerceAtLeast(CairnMessageFont.MIN_SIZE_SP)
                                }
                            ) {
                                Text(
                                    text = "−",
                                    style = t.titleCard,
                                    color = c.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "$selectedSize sp",
                                style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = c.surfaceAlt,
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier.clickable {
                                    selectedSize = (selectedSize + 1).coerceAtMost(CairnMessageFont.MAX_SIZE_SP)
                                }
                            ) {
                                Text(
                                    text = "+",
                                    style = t.titleCard,
                                    color = c.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Slider(
                        value = selectedSize.toFloat(),
                        onValueChange = {
                            selectedSize = it.toInt().coerceIn(
                                CairnMessageFont.MIN_SIZE_SP,
                                CairnMessageFont.MAX_SIZE_SP
                            )
                        },
                        valueRange = CairnMessageFont.MIN_SIZE_SP.toFloat()..CairnMessageFont.MAX_SIZE_SP.toFloat(),
                        steps = CairnMessageFont.MAX_SIZE_SP - CairnMessageFont.MIN_SIZE_SP - 1,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.border
                        )
                    )
                }

                Text(
                    text = if (isPolish) "KRÓJ CZCIONKI (TYLKO WIADOMOŚCI)" else "TYPEFACE (MESSAGES ONLY)",
                    style = t.labelCaps,
                    color = c.textSecondary
                )

                CairnMessageFont.entries.forEach { font ->
                    val isSelected = font.id == selectedFontId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedFontId = font.id },
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (isSelected) c.accent.copy(alpha = 0.14f) else c.surfaceAlt,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) c.accent else c.border
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = font.displayName,
                                    fontFamily = font.fontFamily(),
                                    fontWeight = if (font == CairnMessageFont.MONTSERRAT) FontWeight.SemiBold else FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (isSelected) c.accent else c.textPrimary
                                )
                                Text(
                                    text = "${if (isPolish) font.subtitlePl else font.subtitleEn} · ${font.license}",
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                            if (isSelected) {
                                Text(text = "✓", style = t.titleCard, color = c.accent)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedFontId, selectedSize) }) {
                Text(if (isPolish) "Zapisz" else "Save", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
            }
        }
    )
}


@Composable
fun ObserverSettingsDialog(
    prefs: AppPreferences,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onSave: (primaryUrl: String, fallbackEnabled: Boolean, fallbackUrl: String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var primaryUrl by remember(prefs.observerApiUrl) { mutableStateOf(prefs.observerApiUrl) }
    var fallbackEnabled by remember(prefs.litescopeFallbackEnabled) { mutableStateOf(prefs.litescopeFallbackEnabled) }
    var fallbackUrl by remember(prefs.litescopeFallbackUrl) { mutableStateOf(prefs.litescopeFallbackUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Źródła observerów" else "Observer sources",
                style = t.titlePage,
                color = c.accent
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isPolish) {
                        "Zapytanie jest wysyłane wyłącznie na żądanie z menu wiadomości (długie przytrzymanie)."
                    } else {
                        "Queries run strictly on demand from the message long-press menu."
                    },
                    style = t.bodySmall,
                    color = c.textSecondary
                )
                OutlinedTextField(
                    value = primaryUrl,
                    onValueChange = { primaryUrl = it },
                    label = {
                        Text(
                            if (isPolish) "Źródło główne (API)" else "Primary source (API)",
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = c.surfaceAlt,
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.clickable {
                            primaryUrl = AppPreferences.DEFAULT_OBSERVER_API_URL
                        }
                    ) {
                        Text(
                            text = if (isPolish) "Przywróć domyślny" else "Reset default",
                            style = t.monoData,
                            color = c.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isPolish) "Awaryjny liteScope" else "Fallback liteScope",
                            style = t.body,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (isPolish) {
                                "Użyj, gdy źródło główne zwróci błąd lub 404"
                            } else {
                                "Used when primary returns an error or 404"
                            },
                            style = t.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Switch(
                        checked = fallbackEnabled,
                        onCheckedChange = { fallbackEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                if (fallbackEnabled) {
                    OutlinedTextField(
                        value = fallbackUrl,
                        onValueChange = { fallbackUrl = it },
                        label = {
                            Text(
                                if (isPolish) "Adres URL liteScope" else "liteScope URL",
                                style = t.bodySmall
                            )
                        },
                        placeholder = {
                            Text(AppPreferences.DEFAULT_LITESCOPE_URL, style = t.bodySmall, color = c.textDim)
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
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(primaryUrl, fallbackEnabled, fallbackUrl)
            }) {
                Text(if (isPolish) "Zapisz" else "Save", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
            }
        }
    )
}

@Composable
fun NotificationsSettingsScreen(
    prefs: AppPreferences,
    isPolish: Boolean,
    onToggleNotifyDm: (Boolean) -> Unit,
    onToggleNotifyChannel: (Boolean) -> Unit,
    onToggleNotifyMentions: (Boolean) -> Unit,
    onToggleNotifyReconnectMessages: (Boolean) -> Unit,
    onToggleNotifyAdverts: (Boolean) -> Unit,
    onToggleNotifyLowBattery: (Boolean) -> Unit,
    onToggleNotifyUpdates: (Boolean) -> Unit,
    onSaveCustomNotifications: (Boolean, String) -> Unit = { _, _ -> }
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var customEnabled by remember(prefs.notifyCustomKeywords) { mutableStateOf(prefs.notifyCustomKeywords) }
    var customPatterns by remember(prefs.customNotifyPatternsRaw) { mutableStateOf(prefs.customNotifyPatternsRaw) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = if (isPolish) "WIADOMOŚCI I POŁĄCZENIE" else "MESSAGES & CONNECTION",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Wiadomości prywatne (DM)" else "Direct messages (DM)",
                subtitle = if (isPolish) "Powiadomienie przy nowej wiadomości PW" else "Alert on new direct message",
                checked = prefs.notifyDm,
                onCheckedChange = onToggleNotifyDm
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Wiadomości na kanałach" else "Channel messages",
                subtitle = if (isPolish) "Powiadomienie dla niewyciszonych kanałów" else "Alert for unmuted channels",
                checked = prefs.notifyChannel,
                onCheckedChange = onToggleNotifyChannel
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Wzmianki (@nick)" else "Mentions (@nick)",
                subtitle = if (isPolish) "Wiadomości zawierające Twój nick na kanale" else "Channel messages mentioning your nick",
                checked = prefs.notifyMentions,
                onCheckedChange = onToggleNotifyMentions
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Wiadomości po ponownym połączeniu" else "Messages after reconnect",
                subtitle = if (isPolish) {
                    "Podsumowanie liczby wiadomości odebranych podczas rozłączenia BLE"
                } else {
                    "Summary of messages received while disconnected over BLE"
                },
                checked = prefs.notifyReconnectMessages,
                onCheckedChange = onToggleNotifyReconnectMessages
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "SIEĆ I URZĄDZENIE" else "NETWORK & DEVICE",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Nowe adverty węzłów" else "New node adverts",
                subtitle = if (isPolish) "Gdy pojawi się nowy advert węzła w zasięgu" else "When a new node advert is received",
                checked = prefs.notifyAdverts,
                onCheckedChange = onToggleNotifyAdverts
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Alert niskiej baterii" else "Low-battery alert",
                subtitle = if (isPolish) {
                    "Powiadomienie przy spadku baterii ≤${prefs.lowBatteryThresholdPct}%"
                } else {
                    "Alert when companion battery drops ≤${prefs.lowBatteryThresholdPct}%"
                },
                checked = prefs.notifyLowBattery,
                onCheckedChange = onToggleNotifyLowBattery
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "WŁASNE POWIADOMIENIA (FRAZY)" else "CUSTOM NOTIFICATIONS (PATTERNS)",
                style = t.labelCaps,
                color = c.accent,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        item {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (isPolish) "Śledź własne frazy" else "Track custom phrases",
                            style = t.titleCard,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (isPolish) {
                                "Obsługuje * jako dowolny ciąg (np. avn3r90*)"
                            } else {
                                "Supports * wildcard (e.g. avn3r90*)"
                            },
                            style = t.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Switch(
                        checked = customEnabled,
                        onCheckedChange = { en ->
                            customEnabled = en
                            onSaveCustomNotifications(en, customPatterns)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = customPatterns,
                    onValueChange = { customPatterns = it },
                    label = {
                        Text(
                            if (isPolish) "Frazy do śledzenia (1 w linii, np. avn3r90*)" else "Tracked phrases (1 per line, e.g. avn3r90*)",
                            style = t.bodySmall
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSaveCustomNotifications(customEnabled, customPatterns.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isPolish) "Zapisz frazy" else "Save phrases", style = t.titleCard)
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "APLIKACJA" else "APP",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        item {
            NotificationToggleCard(
                title = if (isPolish) "Aktualizacje aplikacji (GitHub)" else "App updates (GitHub)",
                subtitle = if (isPolish) {
                    "Sprawdzanie w tle co ${prefs.autoUpdateIntervalHours}h i powiadomienie o nowej wersji"
                } else {
                    "Background check every ${prefs.autoUpdateIntervalHours}h with update alert"
                },
                checked = prefs.autoUpdateEnabled,
                onCheckedChange = onToggleNotifyUpdates
            )
        }
    }
}

@Composable
private fun NotificationToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    CairnCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, style = t.titleCard, color = c.textPrimary)
                Text(text = subtitle, style = t.bodySmall, color = c.textSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onAccent,
                    checkedTrackColor = c.accent,
                    uncheckedThumbColor = c.textSecondary,
                    uncheckedTrackColor = c.surfaceAlt
                )
            )
        }
    }
}

@Composable
private fun SpamFilterSettingsDialog(
    prefs: AppPreferences,
    blockedContacts: List<ContactEntity>,
    isPolish: Boolean,
    onUnblock: (ContactEntity) -> Unit,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, blockDuplicates: Boolean, blockLinks: Boolean, keywordsRaw: String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    var enabled by remember { mutableStateOf(prefs.spamFilterEnabled) }
    var blockDuplicates by remember { mutableStateOf(prefs.spamBlockDuplicates) }
    var blockLinks by remember { mutableStateOf(prefs.spamBlockLinks) }
    var keywordsRaw by remember { mutableStateOf(prefs.spamBlockedKeywordsRaw) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Filtr spamu i blokady" else "Spam filter & blocked",
                style = t.titleCard,
                color = c.warn
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsToggleRow(
                    icon = CairnIcons.Shield,
                    iconTint = c.warn,
                    title = if (isPolish) "Włącz filtr antyspamowy" else "Enable spam filter",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
                SettingsToggleRow(
                    icon = CairnIcons.Refresh,
                    iconTint = c.accent,
                    title = if (isPolish) "Ukrywaj powtórzenia (flood ≤ 60 s)" else "Hide duplicate flood (≤ 60 s)",
                    checked = blockDuplicates,
                    onCheckedChange = { blockDuplicates = it }
                )
                SettingsToggleRow(
                    icon = CairnIcons.Globe,
                    iconTint = c.tabChats,
                    title = if (isPolish) "Ukrywaj wiadomości z linkami" else "Hide messages with links",
                    checked = blockLinks,
                    onCheckedChange = { blockLinks = it }
                )
                OutlinedTextField(
                    value = keywordsRaw,
                    onValueChange = { keywordsRaw = it },
                    label = {
                        Text(
                            if (isPolish) "Blokowane słowa / nicki (1 w linii)" else "Blocked words / nicks (1 per line)",
                            style = t.bodySmall
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (blockedContacts.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isPolish) "ZABLOKOWANE KONTAKTY (${blockedContacts.size})" else "BLOCKED CONTACTS (${blockedContacts.size})",
                        style = t.labelCaps,
                        color = c.textSecondary
                    )
                    blockedContacts.forEach { contact ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = contact.name,
                                style = t.bodySmall,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            TextButton(onClick = { onUnblock(contact) }) {
                                Text(if (isPolish) "Odblokuj" else "Unblock", color = c.ok)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(enabled, blockDuplicates, blockLinks, keywordsRaw) }) {
                Text(if (isPolish) "Zapisz" else "Save", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
            }
        }
    )
}

