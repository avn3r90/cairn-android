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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
    onOpenThemes: () -> Unit,
    onToggleLanguage: (String) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onToggleAutoRetry: (Boolean) -> Unit,
    onOpenQuickReplies: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val isPolish = prefs.languageTag.startsWith("pl")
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
        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(104.dp),
                onClick = onOpenRadioSettings
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CairnIcons.Radio, null, tint = c.tabRadio, modifier = Modifier.size(18.dp))
                    Text(text = s.settingsLora, style = t.titleCard, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = session.selfInfo?.let { "${"%.3f".format(it.freqMHz)} MHz · SF${it.sf}" } ?: s.noData,
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }

        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(104.dp),
                onClick = onOpenConnect
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CairnIcons.Bluetooth, null, tint = c.tabChats, modifier = Modifier.size(18.dp))
                    Text(text = s.settingsConnect, style = t.titleCard, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (session.isConnected) "${s.connected} (${session.transportType?.name})" else s.disconnected,
                    style = t.monoData,
                    color = if (session.isConnected) c.ok else c.textSecondary
                )
            }
        }

        item {
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(104.dp),
                onClick = onOpenThemes
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CairnIcons.Palette, null, tint = c.tabNodes, modifier = Modifier.size(18.dp))
                    Text(text = s.settingsAppearance, style = t.titleCard, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(text = "${s.themeTitle}: ${c.themeId.displayName}", style = t.monoData, color = c.accent)
            }
        }

        item {
            val nextLang = if (prefs.languageTag.startsWith("pl")) "en" else "pl"
            CairnCard(
                modifier = Modifier.fillMaxWidth().height(104.dp),
                onClick = { onToggleLanguage(nextLang) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CairnIcons.Info, null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                    Text(text = s.languageTitle, style = t.titleCard, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (prefs.languageTag.startsWith("pl")) "Polski (PL)" else "English (EN)",
                    style = t.monoData,
                    color = c.accent
                )
            }
        }

        item(span = { GridItemSpan(cols) }) {
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = s.autoReconnectTitle, style = t.titleCard, color = c.textPrimary)
                    Switch(
                        checked = prefs.autoReconnect,
                        onCheckedChange = onToggleAutoReconnect,
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = s.backgroundServiceTitle, style = t.titleCard, color = c.textPrimary)
                    Switch(
                        checked = prefs.backgroundServiceEnabled,
                        onCheckedChange = onToggleBackgroundService,
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPolish) "Auto-ponawianie (3× trasa · 2× flood)" else "Auto-retry (3× path · 2× flood)",
                            style = t.titleCard,
                            color = c.textPrimary
                        )
                    }
                    Switch(
                        checked = prefs.autoRetryEnabled,
                        onCheckedChange = onToggleAutoRetry,
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }
            }
        }

        item(span = { GridItemSpan(cols) }) {
            CairnCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenQuickReplies
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPolish) "Szybkie odpowiedzi" else "Quick replies",
                            style = t.titleCard,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isPolish) "10 szablonów · maks. 32 B UTF-8" else "10 templates · max 32 B UTF-8",
                            style = t.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Text(text = "Aa ›", style = t.monoData, color = c.accent)
                }
            }
        }

        item(span = { GridItemSpan(cols) }) {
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
