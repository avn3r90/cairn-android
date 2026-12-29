package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegionsScreen(
    savedRegions: List<String>,
    defaultRegion: String,
    channels: List<ChannelEntity>,
    isPolish: Boolean,
    onAddRegion: (String) -> Unit,
    onRemoveRegion: (String) -> Unit,
    onSetDefaultRegion: (String) -> Unit,
    onAssignChannelRegion: (channelIndex: Int, region: String?) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var newRegion by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf<String?>(null) }

    // Include any region currently assigned to a channel even if not yet in savedRegions
    val allRegions = remember(savedRegions, channels, defaultRegion) {
        (savedRegions + channels.mapNotNull { it.scopeRegion } + listOf(defaultRegion))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val activeRegion = selectedRegion?.takeIf { sel -> allRegions.any { it.equals(sel, ignoreCase = true) } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (activeRegion != null) {
            val isDefault = activeRegion.equals(defaultRegion, ignoreCase = true)
            val assignedHere = channels.filter { it.scopeRegion.equals(activeRegion, ignoreCase = true) }
            val availableChannels = channels.filter { it.scopeRegion.isNullOrBlank() }

            item {
                CairnCard(
                    modifier = Modifier.fillMaxWidth(),
                    isActive = isDefault,
                    accentOverride = if (isDefault) c.accent else c.tabChats
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .clickable { selectedRegion = null }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Text(text = "‹", style = t.titlePage, color = c.accent)
                            Text(
                                text = if (isPolish) "Regiony" else "Regions",
                                style = t.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = if (isDefault) c.accent.copy(alpha = 0.22f) else c.surfaceAlt,
                                border = BorderStroke(1.dp, if (isDefault) c.accent else c.border),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CairnRadii.sm))
                                    .clickable {
                                        onSetDefaultRegion(if (isDefault) "" else activeRegion)
                                    }
                            ) {
                                Text(
                                    text = if (isDefault) (if (isPolish) "Domyślny ✓" else "Default ✓") else (if (isPolish) "Ustaw dom." else "Set default"),
                                    style = t.labelCaps,
                                    color = if (isDefault) c.accent else c.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = c.surfaceAlt,
                                border = BorderStroke(1.dp, c.danger),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CairnRadii.sm))
                                    .clickable {
                                        onRemoveRegion(activeRegion)
                                        selectedRegion = null
                                    }
                            ) {
                                Text(
                                    text = "✕",
                                    style = t.labelCaps,
                                    color = c.danger,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = activeRegion,
                        style = t.titlePage,
                        color = if (isDefault) c.accent else c.textPrimary
                    )
                    if (isDefault) {
                        Text(
                            text = if (isPolish) "Domyślny region radia" else "Default radio region",
                            style = t.monoData,
                            color = c.accent
                        )
                    }
                }
            }

            item {
                CairnCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPolish) "KANAŁY W TYM REGIONIE (${assignedHere.size})" else "CHANNELS IN THIS REGION (${assignedHere.size})",
                        style = t.labelCaps,
                        color = c.tabChats
                    )
                    Spacer(Modifier.height(8.dp))
                    if (assignedHere.isEmpty()) {
                        Text(
                            text = if (isPolish) "Brak przypisanych kanałów." else "No channels assigned yet.",
                            style = t.bodySmall,
                            color = c.textDim
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            assignedHere.forEach { ch ->
                                val chName = if (ch.name.startsWith("#")) ch.name else "#${ch.name}"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(CairnRadii.sm))
                                        .background(c.surfaceAlt)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = chName, style = t.monoData, color = c.tabChats)
                                    Text(
                                        text = if (isPolish) "Odepnij" else "Remove",
                                        style = t.labelCaps,
                                        color = c.danger,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(CairnRadii.xs))
                                            .clickable { onAssignChannelRegion(ch.index, null) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                CairnCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPolish) "DODAJ KANAŁY DO REGIONU (${availableChannels.size})" else "ADD CHANNELS TO REGION (${availableChannels.size})",
                        style = t.labelCaps,
                        color = c.accent
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isPolish) {
                            "Kanały przypisane już do innego regionu są ukryte."
                        } else {
                            "Channels already assigned to another region are hidden."
                        },
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    if (availableChannels.isEmpty()) {
                        Text(
                            text = if (isPolish) "Wszystkie kanały mają już przypisany region." else "All channels already belong to a region.",
                            style = t.bodySmall,
                            color = c.textDim
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableChannels.forEach { ch ->
                                val chName = if (ch.name.startsWith("#")) ch.name else "#${ch.name}"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(CairnRadii.sm))
                                        .background(c.surfaceAlt)
                                        .clickable { onAssignChannelRegion(ch.index, activeRegion) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = chName, style = t.monoData, color = c.textPrimary)
                                    Text(
                                        text = if (isPolish) "+ Dodaj" else "+ Add",
                                        style = t.labelCaps,
                                        color = c.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Add region bar
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.tabChats) {
                Text(
                    text = if (isPolish) "DODAJ REGION (FLOOD SCOPE)" else "ADD REGION (FLOOD SCOPE)",
                    style = t.labelCaps,
                    color = c.tabChats
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newRegion,
                        onValueChange = { newRegion = it },
                        label = { Text(if (isPolish) "Nazwa regionu (np. pl-mz)" else "Region name (e.g. pl-mz)", style = t.bodySmall) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.tabChats,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedLabelColor = c.tabChats,
                            unfocusedLabelColor = c.textSecondary,
                            cursorColor = c.tabChats
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newRegion.trim().removePrefix("#")
                            if (clean.isNotEmpty()) {
                                onAddRegion(clean)
                                newRegion = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.tabChats, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Dodaj" else "Add", style = t.titleCard)
                    }
                }
            }
        }

        if (allRegions.isEmpty()) {
            item {
                CairnCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPolish) {
                            "Brak zapisanych regionów. Dodaj np. \"pl-mz\" powyżej, a następnie wejdź w region, aby przypisać kanały."
                        } else {
                            "No saved regions yet. Add one above, then open it to assign channels."
                        },
                        style = t.body,
                        color = c.textSecondary
                    )
                }
            }
        } else {
            items(allRegions, key = { it }) { region ->
                val isDefault = region.equals(defaultRegion, ignoreCase = true)
                val assignedHere = channels.filter { it.scopeRegion.equals(region, ignoreCase = true) }
                val channelPreview = if (assignedHere.isEmpty()) {
                    if (isPolish) "Brak przypisanych kanałów" else "No assigned channels"
                } else {
                    assignedHere.joinToString(", ") { if (it.name.startsWith("#")) it.name else "#${it.name}" }
                }
                CairnCard(
                    modifier = Modifier.fillMaxWidth(),
                    isActive = isDefault,
                    accentOverride = if (isDefault) c.accent else c.border,
                    onClick = { selectedRegion = region }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = region, style = t.titlePage, color = if (isDefault) c.accent else c.textPrimary)
                            Text(
                                text = channelPreview,
                                style = t.bodySmall,
                                color = if (assignedHere.isEmpty()) c.textDim else c.textSecondary
                            )
                            if (isDefault) {
                                Text(
                                    text = if (isPolish) "Domyślny region radia" else "Default radio region",
                                    style = t.monoData,
                                    color = c.accent
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(CairnRadii.sm),
                                color = c.surfaceAlt,
                                border = BorderStroke(1.dp, c.danger),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CairnRadii.sm))
                                    .clickable { onRemoveRegion(region) }
                            ) {
                                Text(
                                    text = "✕",
                                    style = t.labelCaps,
                                    color = c.danger,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Text(text = "›", style = t.titlePage, color = c.accent)
                        }
                    }
                }
            }
        }
    }
}
