package com.cairn.meshcore.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.geo.QrCodeMatrix
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import kotlinx.coroutines.launch

enum class NodeFilter { ALL, FAVORITES, CHAT, REPEATER, ROOM, SENSOR }
enum class NodeSort { NEWEST, OLDEST, HOPS_ASC, HOPS_DESC }
enum class HopFilter { ALL, ZERO_HOP, ONE_TWO, THREE_PLUS, FLOOD }
enum class TimeWindowFilter { ALL, ONE_HOUR, TWENTY_FOUR_HOURS }
enum class NodesSubTab { NODES, TRAFFIC }

data class NodeFilterState(
    val typeFilter: NodeFilter = NodeFilter.ALL,
    val hopFilter: HopFilter = HopFilter.ALL,
    val timeFilter: TimeWindowFilter = TimeWindowFilter.ALL,
    val onlyWithGps: Boolean = false,
    val sort: NodeSort = NodeSort.NEWEST
) {
    val hasActiveFilters: Boolean
        get() = typeFilter != NodeFilter.ALL ||
            hopFilter != HopFilter.ALL ||
            timeFilter != TimeWindowFilter.ALL ||
            onlyWithGps
}

fun filterAndSortNodes(
    contacts: List<ContactEntity>,
    state: NodeFilterState,
    search: String = "",
    onlyWithTimestamp: Boolean = false,
    nowSec: Long = System.currentTimeMillis() / 1000L
): List<ContactEntity> {
    val q = search.trim()
    val filtered = contacts.filter { node ->
        val lastSeen = GeoHelpers.resolveContactLastSeen(node, nowSec)
        if (onlyWithTimestamp && lastSeen <= 0L) return@filter false
        val matchesType = when (state.typeFilter) {
            NodeFilter.ALL -> true
            NodeFilter.FAVORITES -> (node.flags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0
            NodeFilter.CHAT -> ContactType.fromCode(node.typeCode) == ContactType.CHAT
            NodeFilter.REPEATER -> ContactType.fromCode(node.typeCode) == ContactType.REPEATER
            NodeFilter.ROOM -> ContactType.fromCode(node.typeCode) == ContactType.ROOM
            NodeFilter.SENSOR -> ContactType.fromCode(node.typeCode) == ContactType.SENSOR
        }
        val isFlood = node.outPathLen == 0xFF
        val hops = if (isFlood) 0xFF else (node.outPathLen and 63)
        val matchesHops = when (state.hopFilter) {
            HopFilter.ALL -> true
            HopFilter.ZERO_HOP -> !isFlood && hops == 0
            HopFilter.ONE_TWO -> !isFlood && hops in 1..2
            HopFilter.THREE_PLUS -> !isFlood && hops in 3..63
            HopFilter.FLOOD -> isFlood
        }
        val matchesTime = when (state.timeFilter) {
            TimeWindowFilter.ALL -> true
            TimeWindowFilter.ONE_HOUR -> lastSeen >= nowSec - 3600L
            TimeWindowFilter.TWENTY_FOUR_HOURS -> lastSeen >= nowSec - 86400L
        }
        val matchesGps = !state.onlyWithGps || (node.latitude != null && node.longitude != null)
        val matchesSearch = q.isEmpty() ||
            node.name.contains(q, ignoreCase = true) ||
            node.publicKeyHex.contains(q, ignoreCase = true)
        matchesType && matchesHops && matchesTime && matchesGps && matchesSearch
    }
    return when (state.sort) {
        NodeSort.NEWEST -> filtered.sortedByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
        NodeSort.OLDEST -> filtered.sortedWith(
            compareBy<ContactEntity> {
                val ls = GeoHelpers.resolveContactLastSeen(it, nowSec)
                if (ls <= 0L) Long.MAX_VALUE else ls
            }
        )
        NodeSort.HOPS_ASC -> filtered.sortedWith(
            compareBy<ContactEntity> { if (it.outPathLen == 0xFF) Int.MAX_VALUE else (it.outPathLen and 63) }
                .thenByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
        )
        NodeSort.HOPS_DESC -> filtered.sortedWith(
            compareByDescending<ContactEntity> { if (it.outPathLen == 0xFF) 1000 else (it.outPathLen and 63) }
                .thenByDescending { GeoHelpers.resolveContactLastSeen(it, nowSec) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NodesScreen(
    contacts: List<ContactEntity>,
    packets: List<PacketLogEntity>,
    selfInfo: SelfInfo?,
    lastTraceSummary: String?,
    onClearTrace: () -> Unit = {},
    isPolish: Boolean,
    filterState: NodeFilterState = NodeFilterState(),
    onFilterStateChange: (NodeFilterState) -> Unit = {},
    onOpenChat: (ContactEntity) -> Unit,
    onShowOnMap: (ContactEntity) -> Unit,
    onOpenAdmin: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onDiscoverPath: (ContactEntity) -> Unit,
    onResetPath: (ContactEntity) -> Unit,
    onTracePath: (ContactEntity?) -> Unit,
    onShareZeroHop: (ContactEntity) -> Unit,
    onRemoveContact: (ContactEntity) -> Unit,
    onToggleBlock: (ContactEntity) -> Unit = {},
    onExportUri: suspend (ContactEntity?) -> String?,
    onImportUri: suspend (String, String?) -> Boolean
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val scope = rememberCoroutineScope()

    var subTab by remember { mutableStateOf(NodesSubTab.NODES) }
    var search by remember { mutableStateOf("") }
    var selectedNode by remember { mutableStateOf<ContactEntity?>(null) }
    var qrUriToShow by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var expandedPacketId by remember { mutableStateOf<Long?>(null) }

    val filteredContacts = remember(contacts, filterState, search) {
        filterAndSortNodes(contacts = contacts, state = filterState, search = search)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top action row: Mój QR / Dodaj QR / Przełącznik Węzły|Log
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = c.surface,
                border = BorderStroke(1.5.dp, c.tabNodes),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(CairnRadii.sm))
                    .clickable {
                        scope.launch {
                            val uri = onExportUri(null)
                            if (uri != null) {
                                qrUriToShow = (selfInfo?.nodeName ?: "Mój węzeł") to uri
                            }
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isPolish) "Mój QR" else "My QR",
                        style = t.titleCard,
                        color = c.tabNodes
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = c.surface,
                border = BorderStroke(1.5.dp, c.accent),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(CairnRadii.sm))
                    .clickable { showImportSheet = true }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isPolish) "+ Dodaj / QR" else "+ Add / QR",
                        style = t.titleCard,
                        color = c.accent
                    )
                }
            }
        }

        // Sub-tab switcher: Węzły vs Log ruchu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val nodesSelected = subTab == NodesSubTab.NODES
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = if (nodesSelected) c.tabNodes.copy(alpha = 0.20f) else c.surfaceAlt,
                border = BorderStroke(1.dp, if (nodesSelected) c.tabNodes else c.border),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(CairnRadii.sm))
                    .clickable { subTab = NodesSubTab.NODES }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isPolish) "Węzły (${contacts.size})" else "Nodes (${contacts.size})",
                        style = t.labelCaps,
                        color = if (nodesSelected) c.tabNodes else c.textSecondary
                    )
                }
            }
            val trafficSelected = subTab == NodesSubTab.TRAFFIC
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = if (trafficSelected) c.warn.copy(alpha = 0.20f) else c.surfaceAlt,
                border = BorderStroke(1.dp, if (trafficSelected) c.warn else c.border),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(CairnRadii.sm))
                    .clickable { subTab = NodesSubTab.TRAFFIC }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isPolish) "Log ruchu (${packets.size})" else "Traffic (${packets.size})",
                        style = t.labelCaps,
                        color = if (trafficSelected) c.warn else c.textSecondary
                    )
                }
            }
        }

        if (lastTraceSummary != null) {
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = c.surfaceAlt,
                border = BorderStroke(1.dp, c.accent)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = lastTraceSummary,
                        style = t.monoData,
                        color = c.accent,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "✕",
                        style = t.monoData,
                        color = c.textSecondary,
                        modifier = Modifier
                            .clickable { onClearTrace() }
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }

        if (subTab == NodesSubTab.NODES) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text(
                        text = if (isPolish) "Szukaj nazwy lub klucza hex..." else "Search name or hex key...",
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.tabNodes,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val chips = listOf(
                    NodeFilter.ALL to (if (isPolish) "Wszystkie" else "All"),
                    NodeFilter.FAVORITES to "★",
                    NodeFilter.CHAT to "COMP",
                    NodeFilter.REPEATER to "RPT",
                    NodeFilter.ROOM to "ROOM",
                    NodeFilter.SENSOR to "SENS"
                )
                chips.forEach { (f, label) ->
                    val active = filterState.typeFilter == f
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (active) c.tabNodes.copy(alpha = 0.22f) else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (active) c.tabNodes else c.border),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable { onFilterStateChange(filterState.copy(typeFilter = f)) }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = t.labelCaps,
                                color = if (active) c.tabNodes else c.textSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val sortLabel = when (filterState.sort) {
                    NodeSort.NEWEST -> if (isPolish) "Sort: Najnowsze" else "Sort: Newest"
                    NodeSort.OLDEST -> if (isPolish) "Sort: Najstarsze" else "Sort: Oldest"
                    NodeSort.HOPS_ASC -> if (isPolish) "Sort: Skoki ↑" else "Sort: Hops ↑"
                    NodeSort.HOPS_DESC -> if (isPolish) "Sort: Skoki ↓" else "Sort: Hops ↓"
                }
                val sortActive = filterState.sort != NodeSort.NEWEST
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = if (sortActive) c.accentSoft else c.surfaceAlt,
                    border = BorderStroke(1.dp, if (sortActive) c.accent else c.border),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .clickable {
                            val values = NodeSort.entries
                            val next = values[(filterState.sort.ordinal + 1) % values.size]
                            onFilterStateChange(filterState.copy(sort = next))
                        }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = sortLabel,
                            style = t.monoData,
                            color = if (sortActive) c.accent else c.textPrimary
                        )
                    }
                }

                val hopChips = listOf(
                    HopFilter.ZERO_HOP to "0-hop",
                    HopFilter.ONE_TWO to "1-2h",
                    HopFilter.THREE_PLUS to "3+h",
                    HopFilter.FLOOD to "Flood"
                )
                hopChips.forEach { (hf, label) ->
                    val active = filterState.hopFilter == hf
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (active) c.tabNodes.copy(alpha = 0.22f) else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (active) c.tabNodes else c.border),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable {
                                val next = if (active) HopFilter.ALL else hf
                                onFilterStateChange(filterState.copy(hopFilter = next))
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = t.monoData,
                                color = if (active) c.tabNodes else c.textSecondary
                            )
                        }
                    }
                }

                val timeChips = listOf(
                    TimeWindowFilter.ONE_HOUR to "1h",
                    TimeWindowFilter.TWENTY_FOUR_HOURS to "24h"
                )
                timeChips.forEach { (tf, label) ->
                    val active = filterState.timeFilter == tf
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (active) c.warn.copy(alpha = 0.20f) else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (active) c.warn else c.border),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable {
                                val next = if (active) TimeWindowFilter.ALL else tf
                                onFilterStateChange(filterState.copy(timeFilter = next))
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = t.monoData,
                                color = if (active) c.warn else c.textSecondary
                            )
                        }
                    }
                }

                val gpsActive = filterState.onlyWithGps
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = if (gpsActive) c.ok.copy(alpha = 0.20f) else c.surfaceAlt,
                    border = BorderStroke(1.dp, if (gpsActive) c.ok else c.border),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .clickable { onFilterStateChange(filterState.copy(onlyWithGps = !gpsActive)) }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "GPS",
                            style = t.monoData,
                            color = if (gpsActive) c.ok else c.textSecondary
                        )
                    }
                }

                if (filterState.hasActiveFilters || filterState.sort != NodeSort.NEWEST) {
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = c.danger.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable { onFilterStateChange(NodeFilterState()) }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Reset",
                                style = t.monoData,
                                color = c.danger
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredContacts.isEmpty()) {
                    item {
                        CairnCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPolish) "Brak węzłów pasujących do filtra." else "No nodes matching filter.",
                                style = t.body,
                                color = c.textSecondary
                            )
                        }
                    }
                } else {
                    items(filteredContacts, key = { it.publicKeyHex }) { node ->
                        NodeRowCard(
                            node = node,
                            selfInfo = selfInfo,
                            isPolish = isPolish,
                            onClick = { selectedNode = node },
                            onToggleFav = { onToggleFavorite(node) }
                        )
                    }
                }
            }
        } else {
            // Traffic log
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (packets.isEmpty()) {
                    item {
                        CairnCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPolish) "Brak zarejestrowanych pakietów RX." else "No RX packets logged yet.",
                                style = t.body,
                                color = c.textSecondary
                            )
                        }
                    }
                } else {
                    items(packets, key = { it.id }) { pkt ->
                        val expanded = expandedPacketId == pkt.id
                        CairnCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentOverride = c.warn,
                            onClick = { expandedPacketId = if (expanded) null else pkt.id }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = pkt.summary, style = t.titleCard, color = c.warn)
                                Text(
                                    text = "RSSI ${pkt.rssiDbm} · SNR ${"%.1f".format(pkt.snrDb)} dB",
                                    style = t.monoData,
                                    color = c.accent
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Hops: ${pkt.hopCount} · Hash: ${pkt.packetHashHex.take(12).ifEmpty { "—" }}",
                                style = t.monoData,
                                color = c.textSecondary
                            )
                            if (expanded && pkt.pathHex.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Path: ${pkt.pathHex.uppercase()}",
                                    style = t.monoData,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Node detail bottom sheet
    selectedNode?.let { node ->
        val latest = contacts.firstOrNull { it.publicKeyHex == node.publicKeyHex } ?: node
        NodeDetailSheet(
            node = latest,
            allContacts = contacts,
            selfInfo = selfInfo,
            isPolish = isPolish,
            onDismiss = { selectedNode = null },
            onOpenChat = {
                selectedNode = null
                onOpenChat(latest)
            },
            onShowOnMap = {
                selectedNode = null
                onShowOnMap(latest)
            },
            onOpenAdmin = {
                selectedNode = null
                onOpenAdmin(latest)
            },
            onToggleFavorite = { onToggleFavorite(latest) },
            onDiscoverPath = { onDiscoverPath(latest) },
            onResetPath = { onResetPath(latest) },
            onTracePath = { onTracePath(latest) },
            onShareZeroHop = { onShareZeroHop(latest) },
            onShowQr = {
                scope.launch {
                    val uri = onExportUri(latest)
                    if (uri != null) {
                        qrUriToShow = latest.name to uri
                    }
                }
            },
            onRemove = {
                selectedNode = null
                onRemoveContact(latest)
            },
            onToggleBlock = { onToggleBlock(latest) }
        )
    }

    // QR display sheet
    qrUriToShow?.let { (label, uri) ->
        QrDisplaySheet(
            title = label,
            uri = uri,
            isPolish = isPolish,
            onDismiss = { qrUriToShow = null }
        )
    }

    // Import / Add contact sheet
    if (showImportSheet) {
        ImportContactSheet(
            isPolish = isPolish,
            onDismiss = { showImportSheet = false },
            onImport = { raw, customName ->
                scope.launch {
                    if (onImportUri(raw, customName)) {
                        showImportSheet = false
                    }
                }
            }
        )
    }
}

@Composable
private fun NodeRowCard(
    node: ContactEntity,
    selfInfo: SelfInfo?,
    isPolish: Boolean,
    onClick: () -> Unit,
    onToggleFav: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val type = ContactType.fromCode(node.typeCode)
    val typeColor = when (type) {
        ContactType.REPEATER -> c.warn
        ContactType.ROOM -> c.tabChats
        ContactType.SENSOR -> c.ok
        else -> c.tabNodes
    }
    val isFav = (node.flags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0
    val hops = node.outPathLen and 63
    val hashWidth = ((node.outPathLen and 0xC0) ushr 6) + 1
    val pathText = when {
        node.outPathLen == 0xFF -> "Flood"
        hops == 0 -> if (isPolish) "Bezpośrednio" else "Direct"
        else -> "$hops hop · ${hashWidth}B"
    }
    val distText = if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0) && node.latitude != null && node.longitude != null) {
        " · " + GeoHelpers.formatDistance(
            GeoHelpers.haversineMeters(selfInfo.latitude, selfInfo.longitude, node.latitude, node.longitude)
        )
    } else ""

    CairnCard(
        modifier = Modifier.fillMaxWidth(),
        accentOverride = typeColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = typeColor.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, typeColor)
                ) {
                    Text(
                        text = type.shortLabel(),
                        style = t.monoData,
                        color = typeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = node.name,
                    style = t.titleCard,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (isFav) "★" else "☆",
                style = t.titlePage,
                color = if (isFav) c.warn else c.textSecondary,
                modifier = Modifier
                    .clickable { onToggleFav() }
                    .padding(horizontal = 6.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${node.prefixHex.uppercase()} · $pathText$distText",
                style = t.monoData,
                color = c.textSecondary
            )
            Text(
                text = GeoHelpers.formatContactLastSeen(
                    GeoHelpers.resolveContactLastSeen(node),
                    isPolish
                ),
                style = t.monoData,
                color = c.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NodeDetailSheet(
    node: ContactEntity,
    allContacts: List<ContactEntity>,
    selfInfo: SelfInfo?,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit,
    onShowOnMap: () -> Unit,
    onOpenAdmin: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onDiscoverPath: () -> Unit,
    onResetPath: () -> Unit,
    onTracePath: () -> Unit,
    onShareZeroHop: () -> Unit,
    onShowQr: () -> Unit,
    onRemove: () -> Unit,
    onToggleBlock: () -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val clipboard = LocalClipboardManager.current
    val isFav = (node.flags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0
    val hops = remember(node, allContacts) { GeoHelpers.resolvePathHops(node, allContacts) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = node.name, style = t.titlePage, color = c.tabNodes)
                    Text(
                        text = "${ContactType.fromCode(node.typeCode).shortLabel()} · ${node.publicKeyHex.take(16).uppercase()}…",
                        style = t.monoData,
                        color = c.textSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = c.surfaceAlt,
                    border = BorderStroke(1.dp, if (isFav) c.warn else c.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .clickable { onToggleFavorite() }
                ) {
                    Text(
                        text = if (isFav) "★ Ulubiony" else "☆ Ulubiony",
                        style = t.labelCaps,
                        color = if (isFav) c.warn else c.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Key & GPS & Path card
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { clipboard.setText(AnnotatedString(node.publicKeyHex)) },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "KEY: ${node.publicKeyHex.take(24).uppercase()}…",
                        style = t.monoData,
                        color = c.accent
                    )
                    Text(
                        text = if (isPolish) "Kopiuj" else "Copy",
                        style = t.labelCaps,
                        color = c.textSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
                val gpsStr = if (node.latitude != null && node.longitude != null) {
                    val dist = if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)) {
                        " (${GeoHelpers.formatDistance(GeoHelpers.haversineMeters(selfInfo.latitude, selfInfo.longitude, node.latitude, node.longitude))})"
                    } else ""
                    "GPS: ${"%.5f".format(node.latitude)}, ${"%.5f".format(node.longitude)}$dist"
                } else {
                    if (isPolish) "GPS: brak współrzędnych" else "GPS: no coordinates"
                }
                Text(text = gpsStr, style = t.monoData, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                val pathLabel = when {
                    node.outPathLen == 0xFF -> "Flood"
                    hops.isEmpty() -> if (isPolish) "Bezpośrednio (0 hopów)" else "Direct (0 hops)"
                    else -> hops.joinToString(" → ") { (p, contact) -> contact?.name ?: p }
                }
                Text(text = "Trasa: $pathLabel", style = t.monoData, color = c.textPrimary)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionChip(if (isPolish) "Czat" else "Chat", c.tabChats, onOpenChat)
                if (onOpenAdmin != null && (node.typeCode == ContactType.REPEATER.code || node.typeCode == ContactType.ROOM.code || node.typeCode == ContactType.SENSOR.code)) {
                    ActionChip(if (isPolish) "Admin / LPP" else "Admin / LPP", c.warn, onOpenAdmin)
                }
                if (node.latitude != null && node.longitude != null) {
                    ActionChip(if (isPolish) "Na mapie" else "On map", c.tabMap, onShowOnMap)
                }
                ActionChip(if (isPolish) "Wykryj ścieżkę" else "Discover path", c.accent, onDiscoverPath)
                ActionChip("Resetuj ścieżkę", c.textPrimary, onResetPath)
                ActionChip("Trace", c.warn, onTracePath)
                ActionChip(if (isPolish) "Udostępnij 0-hop" else "Share 0-hop", c.tabNodes, onShareZeroHop)
                ActionChip(if (isPolish) "Kod QR" else "QR Code", c.accent, onShowQr)
                ActionChip(
                    label = if (node.isBlocked) {
                        if (isPolish) "Odblokuj" else "Unblock"
                    } else {
                        if (isPolish) "Zablokuj" else "Block"
                    },
                    color = if (node.isBlocked) c.ok else c.warn,
                    onClick = onToggleBlock
                )
                ActionChip(if (isPolish) "Usuń" else "Remove", c.danger, onRemove)
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, color: Color, onClick: () -> Unit) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    Surface(
        shape = RoundedCornerShape(CairnRadii.sm),
        color = c.surfaceAlt,
        border = BorderStroke(1.dp, color),
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(CairnRadii.sm))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(text = label, style = t.labelCaps, color = color)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrDisplaySheet(
    title: String,
    uri: String,
    isPolish: Boolean,
    secretHex: String? = null,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val matrix = remember(uri) { QrCodeMatrix.encode(uri) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "QR: $title", style = t.titlePage, color = c.accent)
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .background(Color.White, RoundedCornerShape(CairnRadii.md))
                    .padding(14.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val n = matrix.size
                    val cell = size.width / n
                    for (r in 0 until n) {
                        for (col in 0 until n) {
                            if (matrix[r][col]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(col * cell, r * cell),
                                    size = Size(cell + 0.5f, cell + 0.5f)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = uri.take(48) + if (uri.length > 48) "…" else "",
                style = t.monoData,
                color = c.textSecondary
            )
            if (!secretHex.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = c.surfaceAlt,
                    border = BorderStroke(1.dp, c.border)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isPolish) "KLUCZ KANAŁU (16 B / HEX)" else "CHANNEL KEY (16 B / HEX)",
                            style = t.labelCaps,
                            color = c.textDim
                        )
                        Text(
                            text = secretHex.lowercase(),
                            style = t.monoData,
                            color = c.accent
                        )
                    }
                }
                Button(
                    onClick = { clipboard.setText(AnnotatedString(secretHex.lowercase())) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.ok),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(if (isPolish) "Kopiuj klucz (hex)" else "Copy key (hex)", style = t.body)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { clipboard.setText(AnnotatedString(uri)) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text(if (isPolish) "Kopiuj URI" else "Copy URI", style = t.titleCard)
                }
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, uri)
                        }
                        context.startActivity(Intent.createChooser(intent, title))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text(if (isPolish) "Udostępnij" else "Share", style = t.titleCard)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportContactSheet(
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onImport: (String, String?) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var raw by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isPolish) "Dodaj węzeł (URI / klucz hex)" else "Add node (URI / hex key)",
                style = t.titlePage,
                color = c.accent
            )
            OutlinedTextField(
                value = raw,
                onValueChange = { raw = it },
                label = { Text("meshcore://... lub 64-znakowy klucz hex", style = t.bodySmall) },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text(if (isPolish) "Nazwa (opcjonalnie dla czystego klucza)" else "Name (optional)", style = t.bodySmall) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onImport(raw, customName.takeIf { it.isNotBlank() }) },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isPolish) "Importuj węzeł" else "Import node", style = t.titleCard)
            }
        }
    }
}
