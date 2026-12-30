package com.cairn.meshcore.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cairn.meshcore.BuildConfig
import com.cairn.meshcore.data.local.AppPreferences
import com.cairn.meshcore.data.update.AppReleaseInfo
import com.cairn.meshcore.data.update.GitHubUpdater
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    release: AppReleaseInfo,
    isPolish: Boolean,
    isDownloading: Boolean,
    downloadProgress: Int,
    errorMessage: String?,
    onDownloadAndInstall: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(CairnRadii.lg),
            color = c.surface,
            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPolish) "Dostępna aktualizacja" else "Update available",
                            style = t.titlePage,
                            color = c.textPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.ok.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, c.ok.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = release.tagName,
                                style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ok,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    val sizeText = GitHubUpdater.formatSizeMb(release.apkSizeBytes)
                    Text(
                        text = buildString {
                            append(if (isPolish) "Zainstalowana: v${BuildConfig.VERSION_NAME}" else "Installed: v${BuildConfig.VERSION_NAME}")
                            if (sizeText.isNotEmpty()) append(" · APK $sizeText")
                        },
                        style = t.monoData,
                        color = c.textDim
                    )
                }

                HorizontalDivider(color = c.border)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (release.notes.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(CairnRadii.md),
                            color = c.surfaceAlt,
                            border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = release.notes,
                                style = t.body.copy(fontSize = 13.sp, lineHeight = 19.sp),
                                color = c.textSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (isDownloading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isPolish) {
                                    "Pobieranie ${release.apkName}… $downloadProgress%"
                                } else {
                                    "Downloading ${release.apkName}… $downloadProgress%"
                                },
                                style = t.monoData,
                                color = c.accent
                            )
                            LinearProgressIndicator(
                                progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = c.accent,
                                trackColor = c.surfaceAlt
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = t.bodySmall,
                            color = c.danger
                        )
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
                    if (!isDownloading) {
                        TextButton(onClick = onSkipVersion) {
                            Text(
                                text = if (isPolish) "Pomiń" else "Skip",
                                color = c.textDim
                            )
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isDownloading) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = if (isPolish) "Później" else "Later",
                                    color = c.textSecondary
                                )
                            }
                        }
                        Button(
                            onClick = onDownloadAndInstall,
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(CairnRadii.sm),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.ok,
                                contentColor = c.onAccent
                            )
                        ) {
                            Text(
                                text = if (isDownloading) {
                                    if (isPolish) "Pobieranie…" else "Downloading…"
                                } else {
                                    if (isPolish) "Pobierz i zainstaluj" else "Download & install"
                                },
                                style = t.titleCard
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateSettingsDialog(
    prefs: AppPreferences,
    isPolish: Boolean,
    isChecking: Boolean,
    statusMessage: String?,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, intervalHours: Int) -> Unit,
    onCheckNow: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var enabled by remember(prefs.autoUpdateEnabled) { mutableStateOf(prefs.autoUpdateEnabled) }
    var intervalHours by remember(prefs.autoUpdateIntervalHours) {
        mutableIntStateOf(prefs.autoUpdateIntervalHours.coerceIn(1, 24))
    }

    val lastCheckText = remember(prefs.lastUpdateCheckMs, isPolish) {
        if (prefs.lastUpdateCheckMs <= 0L) {
            if (isPolish) "nigdy" else "never"
        } else {
            SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(prefs.lastUpdateCheckMs))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                text = if (isPolish) "Aktualizacje (GitHub)" else "Updates (GitHub)",
                style = t.titlePage,
                color = c.accent
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isPolish) {
                        "Wersja: v${BuildConfig.VERSION_NAME} · Ostatnie sprawdzanie: $lastCheckText"
                    } else {
                        "Version: v${BuildConfig.VERSION_NAME} · Last check: $lastCheckText"
                    },
                    style = t.monoData,
                    color = c.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isPolish) "Sprawdzaj automatycznie" else "Auto-check in background",
                            style = t.body,
                            color = c.textPrimary
                        )
                        Text(
                            text = "github.com/${GitHubUpdater.GITHUB_OWNER}/${GitHubUpdater.GITHUB_REPO}",
                            style = t.bodySmall,
                            color = c.textDim
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent)
                    )
                }

                if (enabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isPolish) "INTERWAŁ SPRAWDZANIA" else "CHECK INTERVAL",
                            style = t.labelCaps,
                            color = c.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(4, 5, 6, 12, 24).forEach { hrs ->
                                val active = intervalHours == hrs
                                Surface(
                                    shape = RoundedCornerShape(CairnRadii.sm),
                                    color = if (active) c.accent.copy(alpha = 0.2f) else c.surfaceAlt,
                                    border = BorderStroke(1.dp, if (active) c.accent else c.border),
                                    modifier = Modifier.clickable { intervalHours = hrs }
                                ) {
                                    Text(
                                        text = "${hrs}h",
                                        style = t.monoData,
                                        color = if (active) c.accent else c.textPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onCheckNow,
                    enabled = !isChecking,
                    shape = RoundedCornerShape(CairnRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.ok),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = c.ok,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPolish) "Sprawdzanie…" else "Checking…", style = t.body)
                    } else {
                        Text(if (isPolish) "Sprawdź teraz" else "Check now", style = t.titleCard)
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(enabled, intervalHours) }) {
                Text(if (isPolish) "Zapisz" else "Save", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isPolish) "Zamknij" else "Close", color = c.textSecondary)
            }
        }
    )
}
