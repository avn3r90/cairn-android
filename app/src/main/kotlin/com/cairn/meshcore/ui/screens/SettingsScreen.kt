package com.cairn.meshcore.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.local.AppPreferences
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.components.CairnIcons
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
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
    onToggleLanguage: (String) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onToggleAutoRetry: (Boolean) -> Unit,
    onToggleAutoSyncClock: (Boolean) -> Unit = {},
    onToggleNotifyDm: (Boolean) -> Unit = {},
    onToggleNotifyChannel: (Boolean) -> Unit = {},
    onToggleNotifyMentions: (Boolean) -> Unit = {},
    onToggleNotifyAdverts: (Boolean) -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val isPolish = prefs.languageTag.startsWith("pl")
    val nextLang = if (isPolish) "en" else "pl"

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
            SettingsMenuRow(
                icon = CairnIcons.Palette,
                iconTint = c.tabNodes,
                title = s.settingsAppearance,
                subtitle = "${s.themeTitle}: ${c.themeId.displayName}",
                subtitleColor = c.accent,
                onClick = onOpenThemes
            )
        }

        item {
            SettingsMenuRow(
                icon = CairnIcons.Info,
                iconTint = c.textPrimary,
                title = s.languageTitle,
                subtitle = if (isPolish) "Polski (PL)" else "English (EN)",
                subtitleColor = c.accent,
                onClick = { onToggleLanguage(nextLang) }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "ZACHOWANIE" else "BEHAVIOR",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            SettingsToggleRow(
                title = s.autoReconnectTitle,
                checked = prefs.autoReconnect,
                onCheckedChange = onToggleAutoReconnect
            )
        }

        item {
            SettingsToggleRow(
                title = s.backgroundServiceTitle,
                checked = prefs.backgroundServiceEnabled,
                onCheckedChange = onToggleBackgroundService
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Auto-ponawianie (3× trasa · 2× flood)" else "Auto-retry (3× path · 2× flood)",
                checked = prefs.autoRetryEnabled,
                onCheckedChange = onToggleAutoRetry
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Auto-synchronizacja zegara radia" else "Auto-sync radio clock",
                checked = prefs.autoSyncClock,
                onCheckedChange = onToggleAutoSyncClock
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isPolish) "POWIADOMIENIA" else "NOTIFICATIONS",
                style = t.labelCaps,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Wiadomości prywatne (DM)" else "Direct messages (DM)",
                checked = prefs.notifyDm,
                onCheckedChange = onToggleNotifyDm
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Wiadomości na kanałach" else "Channel messages",
                checked = prefs.notifyChannel,
                onCheckedChange = onToggleNotifyChannel
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Wzmianki (@nick)" else "Mentions (@nick)",
                checked = prefs.notifyMentions,
                onCheckedChange = onToggleNotifyMentions
            )
        }

        item {
            SettingsToggleRow(
                title = if (isPolish) "Nowe adverty węzłów" else "New node adverts",
                checked = prefs.notifyAdverts,
                onCheckedChange = onToggleNotifyAdverts
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Text(text = s.licensesTitle, style = t.titleCard, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "MeshCore (MIT) · CAIRN UI Design (MIT) · meshcore-open (MIT) · Montserrat & JetBrains Mono (SIL OFL 1.1) · usb-serial-for-android (MIT) · osmdroid (Apache 2.0)",
                    style = t.bodySmall,
                    color = c.textSecondary
                )
            }
        }
    }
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
            Text(text = title, style = t.titleCard, color = c.textPrimary, modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
            )
        }
    }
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
