package com.cairn.meshcore.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.cairn.meshcore.data.geo.ChannelQrCodec
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.MeshCoreProtocolHelper
import com.cairn.meshcore.protocol.hexToBytes
import com.cairn.meshcore.protocol.toHex
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChatFilter { ALL, UNREAD, PEOPLE, CHANNELS }

enum class ChannelSortMode {
    LATEST, DEFAULT, MANUAL;

    companion object {
        fun fromCode(code: String): ChannelSortMode = when (code.uppercase()) {
            "DEFAULT" -> DEFAULT
            "MANUAL" -> MANUAL
            else -> LATEST
        }
    }
}

data class ConversationSummary(
    val key: String,
    val title: String,
    val isChannel: Boolean,
    val isPublicChannel: Boolean,
    val isRoom: Boolean,
    val isMuted: Boolean,
    val lastMessage: MessageEntity?,
    val unreadCount: Int,
    val unreadMentionCount: Int = 0,
    val contact: ContactEntity?,
    val channel: ChannelEntity?
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    contacts: List<ContactEntity>,
    channels: List<ChannelEntity>,
    messages: List<MessageEntity>,
    selfName: String? = null,
    isPolish: Boolean,
    channelSortMode: ChannelSortMode = ChannelSortMode.LATEST,
    channelManualOrder: List<Int> = emptyList(),
    favoriteChannelIndices: Set<Int> = emptySet(),
    onChangeChannelSortMode: (ChannelSortMode) -> Unit = {},
    onUpdateChannelManualOrder: (List<Int>) -> Unit = {},
    onToggleFavoriteChannel: (Int) -> Unit = {},
    onAdvertZeroHop: () -> Unit = {},
    onAdvertFlood: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenConversation: (ConversationSummary) -> Unit,
    onJoinChannel: (String, ByteArray) -> Unit,
    onMarkAllRead: () -> Unit,
    onToggleMuteChannel: (Int, Boolean) -> Unit,
    onLeaveChannel: (Int) -> Unit,
    onDeleteConversation: (String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    var filter by remember { mutableStateOf(ChatFilter.ALL) }
    var showNewPicker by remember { mutableStateOf(false) }
    var showJoinChannel by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var qrChannelTarget by remember { mutableStateOf<ChannelEntity?>(null) }

    val summaries = remember(contacts, channels, messages, selfName, channelSortMode, channelManualOrder, favoriteChannelIndices) {
        sortConversationSummaries(
            summaries = buildConversationSummaries(contacts, channels, messages, selfName),
            sortMode = channelSortMode,
            manualOrder = channelManualOrder,
            favoriteChannels = favoriteChannelIndices
        )
    }

    val filtered = remember(summaries, filter) {
        when (filter) {
            ChatFilter.ALL -> summaries
            ChatFilter.UNREAD -> summaries.filter { it.unreadCount > 0 }
            ChatFilter.PEOPLE -> summaries.filter { !it.isChannel && !it.isRoom }
            ChatFilter.CHANNELS -> summaries.filter { it.isChannel || it.isRoom }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Filter chips + vertical 3-dots menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val items = listOf(
                    ChatFilter.ALL to (if (isPolish) "Wszystkie" else "All"),
                    ChatFilter.UNREAD to (if (isPolish) "Nieprzecz." else "Unread"),
                    ChatFilter.PEOPLE to (if (isPolish) "Osoby" else "People"),
                    ChatFilter.CHANNELS to (if (isPolish) "Kanały" else "Channels")
                )
                items.forEach { (f, label) ->
                    val active = filter == f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .background(if (active) c.tabChats.copy(alpha = 0.2f) else c.surface)
                            .border(1.dp, if (active) c.tabChats else c.border, RoundedCornerShape(CairnRadii.sm))
                            .clickable { filter = f }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = t.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) c.tabChats else c.textSecondary
                        )
                    }
                }
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(CairnRadii.sm))
                        .clickable { showTopMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⋮",
                        style = t.titlePage,
                        color = c.textPrimary
                    )
                }
                DropdownMenu(
                    expanded = showTopMenu,
                    onDismissRequest = { showTopMenu = false },
                    modifier = Modifier.background(c.surface)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPolish) "Nowy kanał" else "New channel",
                                style = t.body,
                                color = c.textPrimary
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            showJoinChannel = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPolish) "Nowa wiadomość PW" else "New direct message",
                                style = t.body,
                                color = c.textPrimary
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            showNewPicker = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPolish) "Oznacz wszystko jako przeczytane" else "Mark all as read",
                                style = t.body,
                                color = c.textPrimary
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            onMarkAllRead()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Advert 0-hop",
                                style = t.body,
                                color = c.accent
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            onAdvertZeroHop()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Advert Flood",
                                style = t.body,
                                color = c.warn
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            onAdvertFlood()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPolish) "Ustawienia" else "Settings",
                                style = t.body,
                                color = c.textSecondary
                            )
                        },
                        onClick = {
                            showTopMenu = false
                            onOpenSettings()
                        }
                    )
                }
            }
        }

        // Channel order mode bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isPolish) "Kolejność:" else "Order:",
                style = t.monoData,
                color = c.textSecondary
            )
            val sortOptions = listOf(
                ChannelSortMode.LATEST to (if (isPolish) "Najnowsza" else "Latest"),
                ChannelSortMode.DEFAULT to (if (isPolish) "Domyślna" else "Default"),
                ChannelSortMode.MANUAL to (if (isPolish) "Ręczna" else "Manual")
            )
            sortOptions.forEach { (mode, label) ->
                val active = channelSortMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .background(if (active) c.accentSoft else c.surfaceAlt)
                        .border(1.dp, if (active) c.accent else c.border, RoundedCornerShape(CairnRadii.xs))
                        .clickable { onChangeChannelSortMode(mode) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        style = t.monoData.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                        color = if (active) c.accent else c.textSecondary
                    )
                }
            }
        }

        // Conversation list
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(filtered, key = { it.key }) { item ->
                val isFavChannel = item.isChannel && item.channel?.index in favoriteChannelIndices
                val nameColor = when {
                    item.isPublicChannel -> c.warn
                    item.isChannel -> c.tabChats
                    item.isRoom -> c.tabNodes
                    else -> c.textPrimary
                }
                val avatarBg = when {
                    item.isPublicChannel -> c.warn
                    item.isChannel -> c.accent
                    item.isRoom -> c.tabNodes
                    else -> c.tabChats
                }
                val avatarText = when {
                    item.isPublicChannel -> "#P"
                    item.isChannel -> "#" + item.title.removePrefix("#").take(1).uppercase()
                    item.isRoom -> "@" + item.title.take(1).uppercase()
                    else -> item.title.take(2).uppercase()
                }
                val last = item.lastMessage
                val preview = when {
                    last == null -> if (isPolish) "Brak wiadomości" else "No messages yet"
                    last.isOutgoing -> "${if (isPolish) "Ty" else "You"}: ${last.text}"
                    item.isChannel && !last.senderName.isNullOrBlank() -> "${last.senderName}: ${last.text}"
                    else -> last.text
                }
                val timeStr = last?.let {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.timestampSeconds * 1000L))
                } ?: ""

                val rowBg = if (item.unreadMentionCount > 0) c.warn.copy(alpha = 0.14f) else Color.Transparent
                val rowBorder = if (item.unreadMentionCount > 0) c.warn.copy(alpha = 0.65f) else Color.Transparent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .background(rowBg)
                        .then(
                            if (rowBorder != Color.Transparent) {
                                Modifier.border(1.dp, rowBorder, RoundedCornerShape(CairnRadii.sm))
                            } else Modifier
                        )
                        .combinedClickable(
                            onClick = { onOpenConversation(item) },
                            onLongClick = { menuTarget = item }
                        )
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = avatarText,
                            style = t.titleCard,
                            color = if (item.isPublicChannel || item.isChannel) c.onAccent else Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isFavChannel) {
                                    Text(
                                        text = "★",
                                        style = t.bodySmall,
                                        color = c.warn
                                    )
                                }
                                Text(
                                    text = if (item.isRoom && !item.title.startsWith("@")) "@${item.title}" else item.title,
                                    style = t.titleCard,
                                    color = nameColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.isMuted) {
                                    MutedBellIcon(
                                        color = c.textDim,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            val region = if (item.isChannel) item.channel?.scopeRegion?.trim()?.takeIf { it.isNotEmpty() } else null
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (region != null) {
                                    Text(
                                        text = region,
                                        style = t.monoData,
                                        color = c.accent
                                    )
                                }
                                if (timeStr.isNotEmpty()) {
                                    Text(
                                        text = timeStr,
                                        style = t.monoData,
                                        color = if (item.unreadCount > 0) c.ok else c.textDim
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preview,
                                style = t.bodySmall,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.unreadMentionCount > 0 || item.unreadCount > 0) {
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (item.unreadMentionCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(CairnRadii.pill))
                                                .background(c.warn)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "@${item.unreadMentionCount}",
                                                style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = c.background
                                            )
                                        }
                                    }
                                    if (item.unreadCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(CairnRadii.pill))
                                                .background(c.ok)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = item.unreadCount.toString(),
                                                style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = c.onAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (channelSortMode == ChannelSortMode.MANUAL && item.isChannel && item.channel != null) {
                        val sameGroupChannelIndices = filtered
                            .filter { it.isChannel && it.channel != null && ((it.channel.index in favoriteChannelIndices) == isFavChannel) }
                            .map { it.channel!!.index }
                        val posInGroup = sameGroupChannelIndices.indexOf(item.channel.index)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(CairnRadii.xs))
                                    .background(c.surfaceAlt)
                                    .border(1.dp, c.border, RoundedCornerShape(CairnRadii.xs))
                                    .clickable(enabled = posInGroup > 0) {
                                        val allChannelOrder = summaries
                                            .filter { it.isChannel && it.channel != null }
                                            .map { it.channel!!.index }
                                            .toMutableList()
                                        val curIdx = allChannelOrder.indexOf(item.channel.index)
                                        val prevCh = sameGroupChannelIndices[posInGroup - 1]
                                        val prevIdx = allChannelOrder.indexOf(prevCh)
                                        if (curIdx >= 0 && prevIdx >= 0) {
                                            allChannelOrder[curIdx] = prevCh
                                            allChannelOrder[prevIdx] = item.channel.index
                                            onUpdateChannelManualOrder(allChannelOrder)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "↑",
                                    style = t.monoData,
                                    color = if (posInGroup > 0) c.accent else c.textDim
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(CairnRadii.xs))
                                    .background(c.surfaceAlt)
                                    .border(1.dp, c.border, RoundedCornerShape(CairnRadii.xs))
                                    .clickable(enabled = posInGroup in 0 until sameGroupChannelIndices.lastIndex) {
                                        val allChannelOrder = summaries
                                            .filter { it.isChannel && it.channel != null }
                                            .map { it.channel!!.index }
                                            .toMutableList()
                                        val curIdx = allChannelOrder.indexOf(item.channel.index)
                                        val nextCh = sameGroupChannelIndices[posInGroup + 1]
                                        val nextIdx = allChannelOrder.indexOf(nextCh)
                                        if (curIdx >= 0 && nextIdx >= 0) {
                                            allChannelOrder[curIdx] = nextCh
                                            allChannelOrder[nextIdx] = item.channel.index
                                            onUpdateChannelManualOrder(allChannelOrder)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "↓",
                                    style = t.monoData,
                                    color = if (posInGroup in 0 until sameGroupChannelIndices.lastIndex) c.accent else c.textDim
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPicker) {
        NewMessagePickerSheet(
            contacts = contacts.filter { it.typeCode != ContactType.REPEATER.code && !it.isBlocked },
            channels = channels,
            isPolish = isPolish,
            onDismiss = { showNewPicker = false },
            onSelectContact = { contact ->
                showNewPicker = false
                val summary = summaries.firstOrNull { it.key == contact.prefixHex }
                    ?: ConversationSummary(
                        key = contact.prefixHex,
                        title = contact.name,
                        isChannel = false,
                        isPublicChannel = false,
                        isRoom = contact.typeCode == ContactType.ROOM.code,
                        isMuted = false,
                        lastMessage = null,
                        unreadCount = 0,
                        contact = contact,
                        channel = null
                    )
                onOpenConversation(summary)
            },
            onSelectChannel = { ch ->
                showNewPicker = false
                val key = "ch:${ch.index}"
                val summary = summaries.firstOrNull { it.key == key }
                    ?: ConversationSummary(
                        key = key,
                        title = if (ch.name.startsWith("#")) ch.name else "#${ch.name}",
                        isChannel = true,
                        isPublicChannel = ch.index == 0,
                        isRoom = false,
                        isMuted = ch.isMuted,
                        lastMessage = null,
                        unreadCount = 0,
                        contact = null,
                        channel = ch
                    )
                onOpenConversation(summary)
            }
        )
    }

    if (showJoinChannel) {
        JoinChannelSheet(
            isPolish = isPolish,
            onDismiss = { showJoinChannel = false },
            onJoin = { name, key ->
                showJoinChannel = false
                onJoinChannel(name, key)
            }
        )
    }

    menuTarget?.let { target ->
        ConversationMenuSheet(
            target = target,
            isFavorite = target.isChannel && target.channel?.index in favoriteChannelIndices,
            isPolish = isPolish,
            onDismiss = { menuTarget = null },
            onToggleFavorite = {
                target.channel?.let { onToggleFavoriteChannel(it.index) }
                menuTarget = null
            },
            onMarkAllRead = {
                menuTarget = null
                onMarkAllRead()
            },
            onToggleMute = {
                target.channel?.let { onToggleMuteChannel(it.index, !it.isMuted) }
                menuTarget = null
            },
            onShowChannelQr = {
                qrChannelTarget = target.channel
                menuTarget = null
            },
            onLeaveChannel = {
                target.channel?.let { onLeaveChannel(it.index) }
                menuTarget = null
            },
            onDeleteChat = {
                onDeleteConversation(target.key)
                menuTarget = null
            }
        )
    }

    qrChannelTarget?.let { ch ->
        val uri = remember(ch.name, ch.secretHex) {
            ChannelQrCodec.encodeChannelUri(ch.name, ch.secretHex)
        }
        QrDisplaySheet(
            title = if (ch.name.startsWith("#")) ch.name else "#${ch.name}",
            uri = uri,
            secretHex = ch.secretHex,
            isPolish = isPolish,
            onDismiss = { qrChannelTarget = null }
        )
    }
}

fun buildConversationSummaries(
    contacts: List<ContactEntity>,
    channels: List<ChannelEntity>,
    messages: List<MessageEntity>,
    selfName: String? = null
): List<ConversationSummary> {
    val result = mutableListOf<ConversationSummary>()
    val byKey = messages.groupBy { it.conversationKey }
    val myNick = selfName?.trim().orEmpty()

    fun countMentions(msgs: List<MessageEntity>): Int {
        if (myNick.isEmpty()) return 0
        return msgs.count {
            !it.isRead && !it.isOutgoing && (
                it.text.contains("@[$myNick]", ignoreCase = true) ||
                    it.text.contains("@$myNick", ignoreCase = true)
                )
        }
    }

    // 1. All joined channels (visible even before first message, per Cairn 141)
    for (ch in channels) {
        val key = "ch:${ch.index}"
        val msgs = byKey[key].orEmpty()
        val displayTitle = if (ch.name.startsWith("#")) ch.name else "#${ch.name}"
        result.add(
            ConversationSummary(
                key = key,
                title = displayTitle,
                isChannel = true,
                isPublicChannel = ch.index == 0,
                isRoom = false,
                isMuted = ch.isMuted,
                lastMessage = msgs.maxByOrNull { it.timestampSeconds },
                unreadCount = msgs.count { !it.isRead && !it.isOutgoing },
                unreadMentionCount = countMentions(msgs),
                contact = null,
                channel = ch
            )
        )
    }

    // 2. Direct conversations & Room servers that have messages
    val contactByPrefix = contacts.associateBy { it.prefixHex }
    for ((key, msgs) in byKey) {
        if (key.startsWith("ch:")) continue
        val contact = contactByPrefix[key]
        result.add(
            ConversationSummary(
                key = key,
                title = contact?.name ?: key.take(8),
                isChannel = false,
                isPublicChannel = false,
                isRoom = contact?.typeCode == ContactType.ROOM.code,
                isMuted = false,
                lastMessage = msgs.maxByOrNull { it.timestampSeconds },
                unreadCount = msgs.count { !it.isRead && !it.isOutgoing },
                unreadMentionCount = countMentions(msgs),
                contact = contact,
                channel = null
            )
        )
    }

    return result.sortedByDescending { it.lastMessage?.timestampSeconds ?: 0L }
}

fun sortConversationSummaries(
    summaries: List<ConversationSummary>,
    sortMode: ChannelSortMode,
    manualOrder: List<Int>,
    favoriteChannels: Set<Int>
): List<ConversationSummary> {
    val manualRank = manualOrder.withIndex().associate { it.value to it.index }

    fun compareNonPinned(a: ConversationSummary, b: ConversationSummary): Int {
        return when (sortMode) {
            ChannelSortMode.LATEST -> {
                val tsCmp = (b.lastMessage?.timestampSeconds ?: 0L).compareTo(a.lastMessage?.timestampSeconds ?: 0L)
                if (tsCmp != 0) tsCmp else (a.channel?.index ?: Int.MAX_VALUE).compareTo(b.channel?.index ?: Int.MAX_VALUE)
            }
            ChannelSortMode.DEFAULT -> {
                when {
                    a.isChannel && b.isChannel -> (a.channel?.index ?: 0).compareTo(b.channel?.index ?: 0)
                    a.isChannel -> -1
                    b.isChannel -> 1
                    else -> (b.lastMessage?.timestampSeconds ?: 0L).compareTo(a.lastMessage?.timestampSeconds ?: 0L)
                }
            }
            ChannelSortMode.MANUAL -> {
                when {
                    a.isChannel && b.isChannel -> {
                        val ra = manualRank[a.channel?.index] ?: Int.MAX_VALUE
                        val rb = manualRank[b.channel?.index] ?: Int.MAX_VALUE
                        val rCmp = ra.compareTo(rb)
                        if (rCmp != 0) rCmp else (a.channel?.index ?: 0).compareTo(b.channel?.index ?: 0)
                    }
                    a.isChannel -> -1
                    b.isChannel -> 1
                    else -> (b.lastMessage?.timestampSeconds ?: 0L).compareTo(a.lastMessage?.timestampSeconds ?: 0L)
                }
            }
        }
    }

    val favorites = summaries
        .filter { it.isChannel && it.channel?.index in favoriteChannels }
        .sortedWith(::compareNonPinned)
    val others = summaries
        .filterNot { it.isChannel && it.channel?.index in favoriteChannels }
        .sortedWith(::compareNonPinned)
    return favorites + others
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewMessagePickerSheet(
    contacts: List<ContactEntity>,
    channels: List<ChannelEntity>,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onSelectContact: (ContactEntity) -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPolish) "Nowa wiadomość" else "New message",
                style = t.titlePage,
                color = c.tabChats
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (isPolish) "Szukaj…" else "Search…", style = t.body) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filteredCh = channels.filter { it.name.contains(query, ignoreCase = true) }
                val filteredContacts = contacts.filter { it.name.contains(query, ignoreCase = true) }

                items(filteredCh, key = { "ch_${it.index}" }) { ch ->
                    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = { onSelectChannel(ch) }) {
                        Text(
                            text = if (ch.name.startsWith("#")) ch.name else "#${ch.name}",
                            style = t.titleCard,
                            color = if (ch.index == 0) c.warn else c.tabChats
                        )
                    }
                }
                items(filteredContacts, key = { it.publicKeyHex }) { contact ->
                    val isRoom = contact.typeCode == ContactType.ROOM.code
                    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = { onSelectContact(contact) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isRoom) "@${contact.name}" else contact.name,
                                style = t.titleCard,
                                color = if (isRoom) c.tabNodes else c.textPrimary
                            )
                            Text(
                                text = if (contact.outPathLen == 0xFF) "flood" else "${contact.outPathLen and 63} skoków",
                                style = t.monoData,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinChannelSheet(
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String, ByteArray) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    var mode by remember { mutableIntStateOf(0) } // 0=Hashtag, 1=Private
    var name by remember { mutableStateOf("") }
    var keyHex by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current

    fun applyScannedUri(raw: String) {
        val parsed = ChannelQrCodec.parseChannelUri(raw)
        if (parsed != null) {
            mode = 1
            name = parsed.first
            keyHex = parsed.second.toHex()
            errorMsg = null
            statusMsg = if (isPolish) {
                "Wczytano kanał i klucz: ${parsed.first}"
            } else {
                "Loaded channel & key: ${parsed.first}"
            }
        } else {
            statusMsg = null
            errorMsg = if (isPolish) {
                "Nieprawidłowy kod QR kanału (wymagany meshcore://channel/add?...)"
            } else {
                "Invalid channel QR code (expected meshcore://channel/add?...)"
            }
        }
    }

    val qrScannerLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            applyScannedUri(contents)
        }
    }

    fun launchQrScan() {
        val opts = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(if (isPolish) "Zeskanuj kod QR kanału MeshCore" else "Scan MeshCore channel QR code")
            setBeepEnabled(true)
            setOrientationLocked(false)
        }
        qrScannerLauncher.launch(opts)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchQrScan()
        } else {
            errorMsg = if (isPolish) "Brak uprawnień do aparatu" else "Camera permission denied"
        }
    }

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
                text = if (isPolish) "Dołącz do kanału" else "Join channel",
                style = t.titlePage,
                color = c.tabChats
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            launchQrScan()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accentSoft, contentColor = c.accent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text(if (isPolish) "Skanuj QR" else "Scan QR", style = t.body)
                }
                Button(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.isBlank()) {
                            errorMsg = if (isPolish) "Schowek jest pusty" else "Clipboard is empty"
                        } else {
                            applyScannedUri(clip)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.textPrimary),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text(if (isPolish) "Wklej URI" else "Paste URI", style = t.body)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hashtag (#)" to 0, (if (isPolish) "Prywatny (klucz)" else "Private (key)") to 1).forEach { (lbl, idx) ->
                    val active = mode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .background(if (active) c.accentSoft else c.surfaceAlt)
                            .border(1.dp, if (active) c.accent else c.border, RoundedCornerShape(CairnRadii.sm))
                            .clickable { mode = idx; errorMsg = null }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, style = t.body, color = if (active) c.accent else c.textSecondary)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text(if (mode == 0) "#nazwa-kanału" else (if (isPolish) "Nazwa kanału" else "Channel name")) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (mode == 1) {
                OutlinedTextField(
                    value = keyHex,
                    onValueChange = { keyHex = it.filter { ch -> ch.isDigit() || ch.lowercaseChar() in 'a'..'f' }; errorMsg = null },
                    label = { Text(if (isPolish) "Klucz 16 B (32 znaki hex)" else "16-byte key (32 hex chars)") },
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
                    onClick = {
                        val rnd = ByteArray(16)
                        SecureRandom().nextBytes(rnd)
                        keyHex = rnd.toHex()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                    shape = RoundedCornerShape(CairnRadii.sm),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(if (isPolish) "Wygeneruj losowy klucz" else "Generate random key", style = t.body)
                }
            }

            if (statusMsg != null) {
                Text(text = statusMsg!!, style = t.bodySmall, color = c.ok)
            }
            if (errorMsg != null) {
                Text(text = errorMsg!!, style = t.bodySmall, color = c.danger)
            }

            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        errorMsg = if (isPolish) "Podaj nazwę kanału" else "Enter channel name"
                        return@Button
                    }
                    if (mode == 0) {
                        val normalized = if (cleanName.startsWith("#")) cleanName else "#$cleanName"
                        onJoin(normalized, MeshCoreProtocolHelper.hashtagChannelKey(normalized))
                    } else {
                        if (keyHex.length != 32) {
                            errorMsg = if (isPolish) "Klucz musi mieć dokładnie 32 znaki hex (16 bajtów)" else "Key must be 32 hex chars"
                            return@Button
                        }
                        onJoin(cleanName, keyHex.hexToBytes())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isPolish) "Dołącz" else "Join", style = t.titleCard)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationMenuSheet(
    target: ConversationSummary,
    isFavorite: Boolean,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkAllRead: () -> Unit,
    onToggleMute: () -> Unit,
    onShowChannelQr: () -> Unit = {},
    onLeaveChannel: () -> Unit,
    onDeleteChat: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = target.title, style = t.titlePage, color = c.accent)
            if (target.isChannel && target.channel != null) {
                CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onToggleFavorite) {
                    Text(
                        text = if (isFavorite) {
                            if (isPolish) "☆ Odepnij kanał z ulubionych" else "☆ Unpin favorite channel"
                        } else {
                            if (isPolish) "★ Przypnij kanał u góry (ulubiony)" else "★ Pin channel as favorite"
                        },
                        style = t.titleCard,
                        color = c.warn
                    )
                }
            }
            CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onMarkAllRead) {
                Text(if (isPolish) "Oznacz wszystko jako przeczytane" else "Mark all read", style = t.titleCard, color = c.textPrimary)
            }
            if (target.isChannel && target.channel != null) {
                if (target.channel.index != 0 && target.channel.secretHex.length == 32) {
                    CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.ok, onClick = onShowChannelQr) {
                        Text(
                            text = if (isPolish) "Pokaż QR / klucz kanału" else "Show channel QR / key",
                            style = t.titleCard,
                            color = c.ok
                        )
                    }
                }
                CairnCard(modifier = Modifier.fillMaxWidth(), onClick = onToggleMute) {
                    Text(
                        text = if (target.isMuted) {
                            if (isPolish) "Wyłącz wyciszenie" else "Unmute channel"
                        } else {
                            if (isPolish) "Wycisz kanał" else "Mute channel"
                        },
                        style = t.titleCard,
                        color = c.textPrimary
                    )
                }
                if (target.channel.index != 0) {
                    CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.danger, onClick = onLeaveChannel) {
                        Text(if (isPolish) "Opuść kanał" else "Leave channel", style = t.titleCard, color = c.danger)
                    }
                }
            }
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.danger, onClick = onDeleteChat) {
                Text(if (isPolish) "Usuń historię czatu" else "Delete chat history", style = t.titleCard, color = c.danger)
            }
        }
    }
}

@Composable
private fun MutedBellIcon(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        val bellPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.25f, h * 0.70f)
            lineTo(w * 0.25f, h * 0.44f)
            cubicTo(w * 0.25f, h * 0.22f, w * 0.75f, h * 0.22f, w * 0.75f, h * 0.44f)
            lineTo(w * 0.75f, h * 0.70f)
            lineTo(w * 0.85f, h * 0.78f)
            lineTo(w * 0.15f, h * 0.78f)
            close()
        }
        drawPath(
            path = bellPath,
            color = color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(w * 0.42f, h * 0.86f),
            end = androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.86f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.16f),
            end = androidx.compose.ui.geometry.Offset(w * 0.84f, h * 0.84f),
            strokeWidth = stroke * 1.15f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}
