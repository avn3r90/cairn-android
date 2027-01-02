package com.cairn.meshcore.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.data.chat.ChatHelpers
import com.cairn.meshcore.data.chat.SpamFilter
import com.cairn.meshcore.data.chat.SpamFilterConfig
import com.cairn.meshcore.data.geo.ChannelQrCodec
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.network.ObserverLookupResult
import com.cairn.meshcore.protocol.MeshCoreProtocolHelper
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    conversation: ConversationSummary,
    messages: List<MessageEntity>,
    selfName: String?,
    selfInfo: SelfInfo? = null,
    recentEmojis: List<String>,
    contacts: List<ContactEntity> = emptyList(),
    pathHashBytes: Int = 1,
    defaultScopeRegion: String? = null,
    spamConfig: SpamFilterConfig = SpamFilterConfig(),
    isPolish: Boolean,
    onMarkRead: () -> Unit,
    onSendText: (text: String, replyToText: String?) -> Unit,
    onResend: (MessageEntity) -> Unit,
    onReact: (MessageEntity, String) -> Unit,
    onDeleteMessage: (MessageEntity) -> Unit,
    onMentionClick: (String) -> Unit = {},
    onOpenDirectChat: (String) -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onShowRouteOnMap: (MessageEntity) -> Unit = {},
    onCheckObservers: suspend (packetHashHex: String) -> ObserverLookupResult = {
        ObserverLookupResult.Error("Observer lookup unavailable", emptyList())
    },
    onResetPath: () -> Unit,
    onDiscoverPath: () -> Unit,
    onLoginRoom: (String) -> Unit,
    onSetChannelScope: (String?) -> Unit,
    onToggleMuteChannel: (Boolean) -> Unit = {},
    onClearConversation: () -> Unit = {},
    targetMessageId: String? = null,
    onConsumedTargetMessage: () -> Unit = {}
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draft by remember(conversation.key) { mutableStateOf(TextFieldValue("")) }
    val composerFocusRequester = remember { FocusRequester() }
    var replyTarget by remember(conversation.key) { mutableStateOf<MessageEntity?>(null) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var readerMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var showChatMenu by remember { mutableStateOf(false) }
    var showChannelQrSheet by remember { mutableStateOf(false) }
    var observerDialogHash by remember { mutableStateOf<String?>(null) }
    var observerLoading by remember { mutableStateOf(false) }
    var observerResult by remember { mutableStateOf<ObserverLookupResult?>(null) }
    var heardByMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var revealedSpamIds by remember(conversation.key) { mutableStateOf<Set<String>>(emptySet()) }

    fun setDraftAtEnd(newText: String) {
        draft = TextFieldValue(text = newText, selection = TextRange(newText.length))
    }

    fun triggerReply(msg: MessageEntity) {
        val targetAuthor = if (msg.isChannel) {
            msg.senderName?.trim()?.takeIf { it.isNotEmpty() }
        } else null
        if (targetAuthor != null) {
            val mention = "@[$targetAuthor] "
            if (!draft.text.contains(mention)) {
                val updated = if (draft.text.isBlank()) mention else "${draft.text.trimEnd()} $mention"
                setDraftAtEnd(updated)
            } else {
                setDraftAtEnd(draft.text)
            }
            runCatching { composerFocusRequester.requestFocus() }
        }
        replyTarget = null
    }
    var showRoomLoginDialog by remember { mutableStateOf(false) }
    var showScopeSheet by remember { mutableStateOf(false) }

    val maxBytes = remember(conversation.isChannel, selfName) {
        if (conversation.isChannel) {
            MeshCoreProtocolHelper.maxChannelMessageBytes(selfName)
        } else {
            MeshCoreProtocolHelper.maxContactMessageBytes(attempt = 0)
        }
    }
    val draftBytes = draft.text.toByteArray(Charsets.UTF_8).size
    val remainingBytes = maxBytes - draftBytes

    val visibleMessages = remember(messages) {
        messages.filterNot { it.isOutgoing && it.deliveryStatus == 0 }
    }
    val hasPendingOutgoing = remember(messages) {
        messages.any { it.isOutgoing && it.deliveryStatus == 0 }
    }

    var unreadMarkerMessageId by remember(conversation.key) { mutableStateOf<String?>(null) }
    var hasScrolledSinceMarker by remember(conversation.key) { mutableStateOf(false) }
    var initialScrollSettled by remember(conversation.key) { mutableStateOf(false) }
    var prevMessagesCount by remember(conversation.key) { mutableIntStateOf(visibleMessages.size) }

    LaunchedEffect(conversation.key, targetMessageId, visibleMessages.isEmpty()) {
        if (visibleMessages.isEmpty()) return@LaunchedEffect
        if (targetMessageId != null) {
            val idx = visibleMessages.indexOfFirst { it.id == targetMessageId }
            if (idx >= 0) {
                listState.scrollToItem(idx)
            } else {
                listState.scrollToItem(visibleMessages.lastIndex)
            }
            initialScrollSettled = true
            onConsumedTargetMessage()
            onMarkRead()
        } else if (!initialScrollSettled) {
            val unreadIdx = visibleMessages.indexOfFirst { !it.isRead && !it.isOutgoing }
            if (unreadIdx >= 0) {
                unreadMarkerMessageId = visibleMessages[unreadIdx].id
                hasScrolledSinceMarker = false
                listState.scrollToItem(unreadIdx)
            } else {
                listState.scrollToItem(visibleMessages.lastIndex)
            }
            initialScrollSettled = true
            onMarkRead()
        }
    }

    LaunchedEffect(visibleMessages.size) {
        val grew = visibleMessages.size > prevMessagesCount
        prevMessagesCount = visibleMessages.size
        if (initialScrollSettled && visibleMessages.isNotEmpty()) {
            onMarkRead()
            if (grew) {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                val nearBottom = lastVisible >= visibleMessages.lastIndex - 3
                val newestIsOutgoing = visibleMessages.last().isOutgoing
                if (nearBottom || newestIsOutgoing) {
                    listState.scrollToItem(visibleMessages.lastIndex)
                }
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress, unreadMarkerMessageId) {
        if (unreadMarkerMessageId != null && listState.isScrollInProgress) {
            hasScrolledSinceMarker = true
        }
    }

    LaunchedEffect(hasScrolledSinceMarker, unreadMarkerMessageId) {
        if (hasScrolledSinceMarker && unreadMarkerMessageId != null) {
            kotlinx.coroutines.delay(5_000L)
            unreadMarkerMessageId = null
        }
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(imeVisible) {
        if (imeVisible && visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    var lastListHeight by remember { mutableIntStateOf(0) }

    val showScrollDown by remember(visibleMessages.size) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 10 && lastVisible <= total - 10
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .navigationBarsPadding()
    ) {
        // Sub-header bar with route & menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val routeText = when {
                conversation.isChannel -> {
                    val sc = conversation.channel?.scopeRegion?.takeIf { it.isNotBlank() }
                        ?: defaultScopeRegion?.takeIf { it.isNotBlank() }
                    val regionLabel = sc ?: (if (isPolish) "globalny" else "global")
                    val seenUsers = messages
                        .asSequence()
                        .filter { !it.isOutgoing && !it.senderName.isNullOrBlank() }
                        .map { it.senderName!!.trim() }
                        .distinct()
                        .count()
                    if (isPolish) {
                        "Kanał · ${messages.size} wiad. · $seenUsers uż. · region: $regionLabel"
                    } else {
                        "Channel · ${messages.size} msgs · $seenUsers users · region: $regionLabel"
                    }
                }
                conversation.contact?.outPathLen == 0xFF -> if (isPolish) "Ścieżka: Flood" else "Path: Flood"
                conversation.contact != null -> {
                    val hops = conversation.contact.outPathLen and 63
                    if (hops == 0) if (isPolish) "Direct (0 skoków)" else "Direct (0 hops)"
                    else "$hops ${if (isPolish) "skoków" else "hops"}"
                }
                else -> ""
            }
            Text(
                text = routeText,
                style = t.monoData,
                color = c.textSecondary,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CairnRadii.xs))
                        .clickable { showChatMenu = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(text = "⋯", style = t.titlePage, color = c.accent)
                }
                androidx.compose.material3.DropdownMenu(
                    expanded = showChatMenu,
                    onDismissRequest = { showChatMenu = false },
                    containerColor = c.surface
                ) {
                    if (conversation.isChannel) {
                        val ch = conversation.channel
                        if (ch != null && ch.index != 0 && ch.secretHex.length == 32) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isPolish) "Klucz / QR kanału" else "Channel QR / key",
                                        style = t.bodySmall,
                                        color = c.ok
                                    )
                                },
                                onClick = {
                                    showChatMenu = false
                                    showChannelQrSheet = true
                                }
                            )
                        }
                        androidx.compose.material3.DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPolish) "Ustaw region (Scope)" else "Set channel Scope",
                                    style = t.bodySmall,
                                    color = c.textPrimary
                                )
                            },
                            onClick = {
                                showChatMenu = false
                                showScopeSheet = true
                            }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (conversation.isMuted) {
                                        if (isPolish) "Wyłącz wyciszenie" else "Unmute channel"
                                    } else {
                                        if (isPolish) "Wycisz kanał" else "Mute channel"
                                    },
                                    style = t.bodySmall,
                                    color = c.textPrimary
                                )
                            },
                            onClick = {
                                showChatMenu = false
                                onToggleMuteChannel(!conversation.isMuted)
                            }
                        )
                    } else if (conversation.contact != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPolish) "Reset ścieżki (Flood)" else "Reset path",
                                    style = t.bodySmall,
                                    color = c.textPrimary
                                )
                            },
                            onClick = {
                                showChatMenu = false
                                onResetPath()
                            }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isPolish) "Wykryj ścieżkę (Find path)" else "Find path",
                                    style = t.bodySmall,
                                    color = c.accent
                                )
                            },
                            onClick = {
                                showChatMenu = false
                                onDiscoverPath()
                            }
                        )
                        if (conversation.isRoom) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isPolish) "Zaloguj do pokoju" else "Log in to room",
                                        style = t.bodySmall,
                                        color = c.tabNodes
                                    )
                                },
                                onClick = {
                                    showChatMenu = false
                                    showRoomLoginDialog = true
                                }
                            )
                        }
                    }
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPolish) "Wyczyść okno rozmowy" else "Clear conversation",
                                style = t.bodySmall,
                                color = c.danger
                            )
                        },
                        onClick = {
                            showChatMenu = false
                            onClearConversation()
                        }
                    )
                }
            }
        }

        // Messages list
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        if (lastListHeight > 0 && size.height < lastListHeight && visibleMessages.isNotEmpty()) {
                            scope.launch { listState.scrollToItem(visibleMessages.lastIndex) }
                        }
                        lastListHeight = size.height
                    },
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(visibleMessages, key = { _, m -> m.id }) { idx, msg ->
                    val prevDay = if (idx > 0) dayLabel(visibleMessages[idx - 1].timestampSeconds, isPolish) else null
                    val curDay = dayLabel(msg.timestampSeconds, isPolish)
                    if (curDay != prevDay) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(text = curDay, style = t.monoData, color = c.textDim)
                        }
                    }

                    if (msg.id == unreadMarkerMessageId) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f).height(1.dp).background(c.accent))
                            Text(
                                text = if (isPolish) "  Nowe wiadomości  " else "  New messages  ",
                                style = t.monoData,
                                color = c.accent
                            )
                            Box(modifier = Modifier.weight(1f).height(1.dp).background(c.accent))
                        }
                    }

                    val myNick = selfName?.trim().orEmpty()
                    val mentionsMe = !msg.isOutgoing && myNick.isNotEmpty() && (
                        msg.text.contains("@[$myNick]", ignoreCase = true) ||
                            msg.text.contains("@$myNick", ignoreCase = true)
                        )
                    val bubbleBg = when {
                        msg.isOutgoing && msg.deliveryStatus == 3 -> Color(0xFF2D0D0B)
                        msg.isOutgoing && msg.deliveryStatus == 0 -> c.surfaceAlt.copy(alpha = 0.72f)
                        msg.isOutgoing -> c.accentSoft
                        mentionsMe -> c.warn.copy(alpha = if (!msg.isRead) 0.18f else 0.11f)
                        else -> c.surfaceAlt
                    }
                    val bubbleBorder = when {
                        msg.isOutgoing && msg.deliveryStatus == 3 -> c.danger
                        msg.isOutgoing && msg.deliveryStatus == 0 -> c.border
                        msg.isOutgoing -> c.accent.copy(alpha = 0.55f)
                        mentionsMe -> if (!msg.isRead) c.warn else c.warn.copy(alpha = 0.65f)
                        else -> c.border
                    }
                    val borderWidth = when {
                        msg.isOutgoing && msg.deliveryStatus == 3 -> 1.5.dp
                        mentionsMe && !msg.isRead -> 1.5.dp
                        else -> 1.dp
                    }
                    val reactions = ChatHelpers.parseReactions(msg.reactionsJson)
                    val swipeOffset = remember(msg.id) { Animatable(0f) }
                    val isSpamMsg = remember(msg.id, spamConfig, visibleMessages.size) {
                        SpamFilter.isSpam(
                            msg = msg,
                            previousMessages = visibleMessages.subList(0, idx),
                            config = spamConfig
                        )
                    }
                    val isSpamRevealed = msg.id in revealedSpamIds

                    if (isSpamMsg && !isSpamRevealed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .background(c.surfaceAlt.copy(alpha = 0.55f))
                                .border(1.dp, c.border.copy(alpha = 0.6f), RoundedCornerShape(CairnRadii.sm))
                                .clickable { revealedSpamIds = revealedSpamIds + msg.id }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPolish) {
                                    "Wiadomość ukryta jako spam · dotknij, aby pokazać"
                                } else {
                                    "Message hidden as spam · tap to show"
                                },
                                style = t.monoData.copy(fontSize = 11.sp),
                                color = c.textDim
                            )
                            Text(
                                text = "▾",
                                style = t.monoData,
                                color = c.textDim
                            )
                        }
                    } else {
                    if (isSpamMsg && isSpamRevealed) {
                        Text(
                            text = if (isPolish) "Ukryj spam ▴" else "Hide spam ▴",
                            style = t.monoData.copy(fontSize = 10.sp),
                            color = c.warn,
                            modifier = Modifier
                                .clickable { revealedSpamIds = revealedSpamIds - msg.id }
                                .padding(bottom = 2.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isOutgoing) Alignment.End else Alignment.Start
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (msg.isOutgoing && msg.deliveryStatus == 3) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(c.danger.copy(alpha = 0.16f))
                                        .border(1.dp, c.danger, CircleShape)
                                        .clickable { onResend(msg) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    RetryArrowIcon(
                                        color = c.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                                    .widthIn(max = 310.dp)
                                    .clip(RoundedCornerShape(CairnRadii.md))
                                    .background(bubbleBg)
                                    .border(borderWidth, bubbleBorder, RoundedCornerShape(CairnRadii.md))
                                    .pointerInput(msg.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (abs(swipeOffset.value) >= 64f) {
                                                    triggerReply(msg)
                                                }
                                                scope.launch { swipeOffset.animateTo(0f) }
                                            },
                                            onDragCancel = {
                                                scope.launch { swipeOffset.animateTo(0f) }
                                            },
                                            onHorizontalDrag = { _, dragAmount ->
                                                val next = (swipeOffset.value + dragAmount).coerceIn(-110f, 110f)
                                                scope.launch { swipeOffset.snapTo(next) }
                                            }
                                        )
                                    }
                                    .combinedClickable(
                                        onClick = { readerMessage = msg },
                                        onLongClick = { selectedMessage = msg }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                            if (!msg.isOutgoing && msg.isChannel && !msg.senderName.isNullOrBlank()) {
                                Text(
                                    text = msg.senderName,
                                    style = t.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.tabChats
                                )
                                Spacer(Modifier.height(2.dp))
                            }

                            val renderedText = remember(msg.text, myNick, c.warn, c.accent) {
                                buildAnnotatedString {
                                    append(msg.text)
                                    val occupied = mutableListOf<IntRange>()
                                    // 1. @[Name with spaces]
                                    val bracketRegex = Regex("""@\[([^\]]+)]""")
                                    bracketRegex.findAll(msg.text).forEach { m ->
                                        val nick = m.groupValues[1].trim()
                                        val range = m.range
                                        occupied.add(range)
                                        val isSelf = myNick.isNotEmpty() && nick.equals(myNick, ignoreCase = true)
                                        val style = SpanStyle(
                                            color = if (isSelf) c.warn else c.accent,
                                            background = (if (isSelf) c.warn else c.accent).copy(alpha = if (isSelf) 0.28f else 0.14f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        addLink(
                                            clickable = LinkAnnotation.Clickable(
                                                tag = "mention:$nick",
                                                styles = TextLinkStyles(style = style),
                                                linkInteractionListener = { onMentionClick(nick) }
                                            ),
                                            start = range.first,
                                            end = range.last + 1
                                        )
                                    }
                                    // 2. @SimpleNick (outside @[...])
                                    val plainRegex = Regex("""@([^\s,\.\!\?:;\)\]]+)""")
                                    plainRegex.findAll(msg.text).forEach { m ->
                                        val range = m.range
                                        if (occupied.none { o -> range.first <= o.last && range.last >= o.first }) {
                                            occupied.add(range)
                                            val nick = m.groupValues[1].trim()
                                            val isSelf = myNick.isNotEmpty() && nick.equals(myNick, ignoreCase = true)
                                            val style = SpanStyle(
                                                color = if (isSelf) c.warn else c.accent,
                                                background = (if (isSelf) c.warn else c.accent).copy(alpha = if (isSelf) 0.28f else 0.14f),
                                                fontWeight = FontWeight.Bold
                                            )
                                            addLink(
                                                clickable = LinkAnnotation.Clickable(
                                                    tag = "mention:$nick",
                                                    styles = TextLinkStyles(style = style),
                                                    linkInteractionListener = { onMentionClick(nick) }
                                                ),
                                                start = range.first,
                                                end = range.last + 1
                                            )
                                        }
                                    }
                                    // 3. Web URLs (http://, https://, www.) outside @mentions
                                    val urlRegex = Regex("""(?i)\b(?:https?://|www\.)[^\s<>\]\)\"']+""")
                                    urlRegex.findAll(msg.text).forEach { m ->
                                        var endIdx = m.range.last
                                        while (endIdx > m.range.first && msg.text[endIdx] in listOf('.', ',', '!', '?', ';', ':')) {
                                            endIdx--
                                        }
                                        val range = m.range.first..endIdx
                                        if (occupied.none { o -> range.first <= o.last && range.last >= o.first }) {
                                            val rawUrl = msg.text.substring(range.first, range.last + 1)
                                            val targetUrl = if (rawUrl.startsWith("www.", ignoreCase = true)) "https://$rawUrl" else rawUrl
                                            val style = SpanStyle(
                                                color = c.accent,
                                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                            )
                                            addLink(
                                                url = LinkAnnotation.Url(
                                                    url = targetUrl,
                                                    styles = TextLinkStyles(style = style)
                                                ),
                                                start = range.first,
                                                end = range.last + 1
                                            )
                                            occupied += range
                                        }
                                    }
                                    // 4. #channel hashtags (outside @mentions & URLs)
                                    val hashRegex = Regex("""#([a-zA-Z0-9_\-ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]+)""")
                                    hashRegex.findAll(msg.text).forEach { m ->
                                        val range = m.range
                                        if (occupied.none { o -> range.first <= o.last && range.last >= o.first }) {
                                            val tag = "#${m.groupValues[1]}"
                                            val style = SpanStyle(
                                                color = c.tabChats,
                                                background = c.tabChats.copy(alpha = 0.14f),
                                                fontWeight = FontWeight.Bold
                                            )
                                            addLink(
                                                clickable = LinkAnnotation.Clickable(
                                                    tag = "channel:$tag",
                                                    styles = TextLinkStyles(style = style),
                                                    linkInteractionListener = { onHashtagClick(tag) }
                                                ),
                                                start = range.first,
                                                end = range.last + 1
                                            )
                                            occupied += range
                                        }
                                    }
                                }
                            }
                            Text(text = renderedText, style = t.messageBody, color = c.textPrimary)
                            }
                        }

                        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault())
                            .format(Date(msg.timestampSeconds * 1000L))
                        val region = if (msg.isOutgoing) {
                            msg.scopeRegion?.takeIf { it.isNotBlank() }
                                ?: defaultScopeRegion?.takeIf { it.isNotBlank() }
                        } else {
                            msg.scopeRegion?.takeIf { it.isNotBlank() }
                        }
                        val hashSize = if (msg.pathHashBytes in 1..3) msg.pathHashBytes else pathHashBytes.coerceIn(1, 3)
                        val hopsVal = msg.hopCount ?: 0
                        val metaColor = if (msg.deliveryStatus == 3) c.danger else c.textSecondary
                        val hashColor = when (hashSize) {
                            1 -> c.danger
                            2 -> c.warn
                            else -> c.ok
                        }
                        Row(
                            modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$timeStr /",
                                style = t.monoData.copy(fontSize = 10.sp),
                                color = metaColor
                            )
                            if (!msg.isOutgoing) {
                                if (hopsVal == 0) {
                                    Text(
                                        text = "direct",
                                        style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = c.ok
                                    )
                                    Text(
                                        text = "/",
                                        style = t.monoData.copy(fontSize = 10.sp),
                                        color = metaColor
                                    )
                                } else {
                                    Text(
                                        text = "${hopsVal}h /",
                                        style = t.monoData.copy(fontSize = 10.sp),
                                        color = metaColor
                                    )
                                }
                            }
                            Text(
                                text = "${hashSize}B",
                                style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = hashColor
                            )
                            val suffixText = buildString {
                                if (region != null) append("/ $region")
                                if (msg.isOutgoing) {
                                    when (msg.deliveryStatus) {
                                        0 -> append(
                                            if (msg.retryLabel != null) " / ${msg.retryLabel}"
                                            else if (msg.isChannel) (if (isPolish) " / czekam na RPT…" else " / waiting RPT…")
                                            else " / …"
                                        )
                                        1 -> if (!msg.isChannel) append(" ✓")
                                        2 -> if (!msg.isChannel) append(" ✓✓")
                                        3 -> append(
                                            if (msg.isChannel) {
                                                if (isPolish) " / brak ACK od RPT !" else " / no RPT ACK !"
                                            } else {
                                                if (isPolish) " / nie dostarczono !" else " / not delivered !"
                                            }
                                        )
                                    }
                                }
                            }
                            if (suffixText.isNotEmpty()) {
                                Text(
                                    text = suffixText,
                                    style = t.monoData.copy(fontSize = 10.sp),
                                    color = metaColor
                                )
                            }
                            if (msg.isOutgoing && msg.isChannel && msg.deliveryStatus == 2) {
                                val ackCount = msg.heardCount.coerceAtLeast(1)
                                Text(
                                    text = "/",
                                    style = t.monoData.copy(fontSize = 10.sp),
                                    color = metaColor
                                )
                                Text(
                                    text = "$ackCount ack",
                                    style = t.monoData.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = c.ok
                                )
                            }
                            val totalPaths = (if (msg.pathHex.isNotBlank()) 1 else 0) + msg.altPathsCount
                            if (!msg.isOutgoing && totalPaths > 1) {
                                Text(
                                    text = "/",
                                    style = t.monoData.copy(fontSize = 10.sp),
                                    color = metaColor
                                )
                                BranchedArrowIcon(
                                    color = c.accent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "$totalPaths",
                                    style = t.monoData.copy(fontSize = 10.sp),
                                    color = c.accent
                                )
                            }
                        }

                        if (reactions.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                reactions.forEach { (emoji, cnt) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(CairnRadii.pill))
                                            .background(c.surface)
                                            .border(1.dp, c.border, RoundedCornerShape(CairnRadii.pill))
                                            .clickable { onReact(msg, emoji) }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (cnt > 1) "$emoji $cnt" else emoji,
                                            style = t.bodySmall,
                                            color = c.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            if (showScrollDown) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(c.surface)
                        .border(1.5.dp, c.accent, CircleShape)
                        .clickable {
                            scope.launch {
                                if (visibleMessages.isNotEmpty()) {
                                    val target = visibleMessages.lastIndex
                                    if (target - listState.firstVisibleItemIndex > 30) {
                                        listState.scrollToItem((target - 15).coerceAtLeast(0))
                                    }
                                    listState.animateScrollToItem(target)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "↓", color = c.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        val pendingOutgoingMsg = remember(messages) {
            messages.lastOrNull { it.isOutgoing && it.deliveryStatus == 0 }
        }
        if (pendingOutgoingMsg != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surfaceAlt)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(c.warn)
                )
                val label = pendingOutgoingMsg.retryLabel?.let { " ($it)" }.orEmpty()
                Text(
                    text = if (isPolish) "Wysyłanie… oczekiwanie na ACK$label" else "Sending… waiting for ACK$label",
                    style = t.monoData,
                    color = c.warn
                )
            }
        }

        // @mention autocomplete bar
        val mentionQuery = remember(draft.text) {
            val text = draft.text
            val atIdx = text.lastIndexOf('@')
            if (atIdx >= 0 && (atIdx == 0 || text[atIdx - 1].isWhitespace())) {
                val tail = text.substring(atIdx + 1)
                if (!tail.contains(' ') && !tail.contains('\n') && !tail.contains('[')) tail else null
            } else null
        }
        val mentionCandidates = remember(mentionQuery, messages, contacts, selfName) {
            if (mentionQuery == null) emptyList()
            else {
                val fromThread = messages.asReversed()
                    .mapNotNull { it.senderName?.trim()?.takeIf { n -> n.isNotEmpty() } }
                val fromContacts = contacts.map { it.name.trim() }.filter { it.isNotEmpty() }
                (fromThread + fromContacts)
                    .distinct()
                    .filter { it != selfName && it.contains(mentionQuery, ignoreCase = true) }
                    .take(10)
            }
        }
        if (mentionCandidates.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                mentionCandidates.forEach { nick ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CairnRadii.md))
                            .background(c.surfaceAlt)
                            .border(1.dp, c.accent, RoundedCornerShape(CairnRadii.md))
                            .clickable {
                                val atIdx = draft.text.lastIndexOf('@')
                                if (atIdx >= 0) {
                                    setDraftAtEnd(draft.text.substring(0, atIdx) + "@[$nick] ")
                                    runCatching { composerFocusRequester.requestFocus() }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(text = "@$nick", style = t.monoData, color = c.accent)
                    }
                }
            }
        }

        // Composer bar
        val softWarnColor = if (c.isLight) Color(0xFF9A5B00) else Color(0xFFD9A64A)
        val softDangerColor = if (c.isLight) Color(0xFFB71C1C) else Color(0xFFE57373)
        val limitColor = when {
            remainingBytes <= 5 -> softDangerColor
            remainingBytes <= 20 -> softWarnColor
            else -> null
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.navBarBg)
                .border(1.dp, c.border)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (draft.text.isNotEmpty()) {
                val counterColor = limitColor ?: c.textSecondary
                Text(
                    text = if (isPolish) {
                        "${draft.text.length} zn. · $draftBytes/$maxBytes B (pozostało $remainingBytes B)"
                    } else {
                        "${draft.text.length} ch · $draftBytes/$maxBytes B ($remainingBytes B left)"
                    },
                    style = t.monoData.copy(fontSize = 10.sp),
                    color = counterColor,
                    modifier = Modifier.align(Alignment.End).padding(bottom = 4.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(CairnRadii.md))
                        .background(if (showLocationSheet) c.accentSoft else c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(CairnRadii.md))
                        .clickable {
                            showLocationSheet = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("📍", fontSize = 18.sp)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp, max = 96.dp)
                        .clip(RoundedCornerShape(CairnRadii.md))
                        .background(c.surfaceAlt)
                        .border(
                            1.dp,
                            limitColor ?: if (draft.text.isNotEmpty()) c.accent else c.border,
                            RoundedCornerShape(CairnRadii.md)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.text.isEmpty()) {
                        Text(
                            text = if (isPolish) "Wiadomość..." else "Message...",
                            style = t.body,
                            color = c.textSecondary
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = t.body.copy(color = limitColor ?: c.textPrimary),
                        cursorBrush = SolidColor(limitColor ?: c.accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                            autoCorrectEnabled = true
                        ),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(composerFocusRequester)
                    )
                }

                Button(
                    onClick = {
                        if (draft.text.isNotBlank() && remainingBytes >= 0) {
                            onSendText(draft.text.trim(), null)
                            setDraftAtEnd("")
                            replyTarget = null
                        }
                    },
                    enabled = draft.text.isNotBlank() && remainingBytes >= 0,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(CairnRadii.md),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text(if (isPolish) "Wyślij" else "Send", style = t.titleCard)
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationShareSheet(
            selfInfo = selfInfo,
            isPolish = isPolish,
            onDismiss = { showLocationSheet = false },
            onInsert = { text ->
                setDraftAtEnd(if (draft.text.isBlank()) text else "${draft.text} $text")
                showLocationSheet = false
            },
            onSendNow = { text ->
                onSendText(text, null)
                showLocationSheet = false
            }
        )
    }

    // Message Actions Sheet
    selectedMessage?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = c.surface,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CairnCard(modifier = Modifier.fillMaxWidth(), onClick = {
                    triggerReply(msg)
                    selectedMessage = null
                }) {
                    Text(if (isPolish) "Odpowiedz" else "Reply", style = t.titleCard, color = c.textPrimary)
                }
                if (!msg.isOutgoing && msg.isChannel && !msg.senderName.isNullOrBlank()) {
                    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = {
                        onOpenDirectChat(msg.senderName)
                        selectedMessage = null
                    }) {
                        Text(
                            text = if (isPolish) "Wyślij wiadomość prywatną (${msg.senderName})" else "Send private message (${msg.senderName})",
                            style = t.titleCard,
                            color = c.accent
                        )
                    }
                }
                if (msg.isOutgoing) {
                    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = {
                        onResend(msg)
                        selectedMessage = null
                    }) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isPolish) "Wyślij ponownie" else "Resend",
                                style = t.titleCard,
                                color = c.warn
                            )
                            if (msg.deliveryStatus == 2) {
                                Text(
                                    text = if (isPolish) {
                                        "Ponowne nadanie nawet po ACK (nowy znacznik czasu)"
                                    } else {
                                        "Re-broadcast even after ACK (fresh timestamp)"
                                    },
                                    style = t.bodySmall,
                                    color = c.textDim
                                )
                            }
                        }
                    }
                }
                val hashSize = if (msg.pathHashBytes in 1..3) msg.pathHashBytes else pathHashBytes.coerceIn(1, 3)
                val routeReadable = GeoHelpers.formatRouteReadable(msg.pathHex, hashSize, contacts)
                val routeHashes = GeoHelpers.formatRouteHashes(msg.pathHex, hashSize)
                if (routeReadable.isNotEmpty() || routeHashes.isNotEmpty()) {
                    val copyText = routeHashes.ifEmpty { routeReadable }
                    CairnCard(modifier = Modifier.fillMaxWidth(), onClick = {
                        clipboard.setText(AnnotatedString(copyText))
                        selectedMessage = null
                    }) {
                        Text(
                            text = if (isPolish) "Kopiuj ścieżkę" else "Copy route",
                            style = t.titleCard,
                            color = c.accent
                        )
                    }
                    CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.tabMap, onClick = {
                        onShowRouteOnMap(msg)
                        selectedMessage = null
                    }) {
                        Text(
                            text = if (isPolish) "Pokaż trasę pakietu na mapie" else "Show packet route on map",
                            style = t.titleCard,
                            color = c.tabMap
                        )
                    }
                }
                val pktHash = msg.packetHashHex?.trim()?.takeIf { it.isNotEmpty() }
                CairnCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentOverride = if (pktHash != null) c.ok else c.border,
                    onClick = if (pktHash != null) {
                        {
                            selectedMessage = null
                            observerDialogHash = pktHash
                            observerLoading = true
                            observerResult = null
                            scope.launch {
                                val result = onCheckObservers(pktHash)
                                if (observerDialogHash == pktHash) {
                                    observerResult = result
                                    observerLoading = false
                                }
                            }
                        }
                    } else null
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isPolish) "Sprawdź observerów" else "Check observers",
                            style = t.titleCard,
                            color = if (pktHash != null) c.ok else c.textDim
                        )
                        if (pktHash == null) {
                            Text(
                                text = if (isPolish) "Brak hasha pakietu (brak echa od RPT)" else "No packet hash (no RPT echo)",
                                style = t.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                }
                if (msg.isOutgoing && msg.isChannel && (msg.heardCount > 0 || msg.pathHex.isNotBlank())) {
                    val echoCount = maxOf(msg.heardCount, extractEchoPaths(msg).size)
                    CairnCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentOverride = c.ok,
                        onClick = {
                            heardByMessage = msg
                            selectedMessage = null
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isPolish) {
                                    "Usłyszane repeatery ($echoCount ack)"
                                } else {
                                    "Heard repeaters ($echoCount ack)"
                                },
                                style = t.titleCard,
                                color = c.ok
                            )
                            Text(
                                text = if (isPolish) {
                                    "Lista repeaterów, które powtórzyły ten pakiet"
                                } else {
                                    "Repeaters that echoed this packet back"
                                },
                                style = t.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                }
                CairnCard(modifier = Modifier.fillMaxWidth(), onClick = {
                    clipboard.setText(AnnotatedString(msg.text))
                    selectedMessage = null
                }) {
                    Text(if (isPolish) "Kopiuj tekst" else "Copy text", style = t.titleCard, color = c.textPrimary)
                }
                CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.danger, onClick = {
                    onDeleteMessage(msg)
                    selectedMessage = null
                }) {
                    Text(if (isPolish) "Usuń z telefonu" else "Delete", style = t.titleCard, color = c.danger)
                }
            }
        }
    }

    if (showChannelQrSheet) {
        val ch = conversation.channel
        if (ch != null && ch.secretHex.length == 32) {
            val uri = remember(ch.name, ch.secretHex) {
                ChannelQrCodec.encodeChannelUri(ch.name, ch.secretHex)
            }
            QrDisplaySheet(
                title = if (ch.name.startsWith("#")) ch.name else "#${ch.name}",
                uri = uri,
                secretHex = ch.secretHex,
                isPolish = isPolish,
                onDismiss = { showChannelQrSheet = false }
            )
        } else {
            showChannelQrSheet = false
        }
    }

    heardByMessage?.let { msg ->
        EchoingRepeatersDialog(
            msg = msg,
            contacts = contacts,
            defaultHashBytes = pathHashBytes.coerceIn(1, 3),
            isPolish = isPolish,
            onDismiss = { heardByMessage = null }
        )
    }

    // Observer Lookup Results Dialog
    observerDialogHash?.let { hash ->
        ObserverLookupDialog(
            packetHash = hash,
            isLoading = observerLoading,
            result = observerResult,
            contacts = contacts,
            isPolish = isPolish,
            onRetry = {
                observerLoading = true
                observerResult = null
                scope.launch {
                    val result = onCheckObservers(hash)
                    if (observerDialogHash == hash) {
                        observerResult = result
                        observerLoading = false
                    }
                }
            },
            onDismiss = {
                observerDialogHash = null
                observerLoading = false
                observerResult = null
            }
        )
    }

    // Reader / Details Sheet
    readerMessage?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { readerMessage = null },
            containerColor = c.surface,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = if (isPolish) "Szczegóły wiadomości" else "Message details", style = t.titlePage, color = c.accent)
                Text(text = msg.text, style = t.messageBody, color = c.textPrimary)
                val meta = buildString {
                    msg.hopCount?.let { append("Skoki: $it  ") }
                    msg.snrDb?.let { append("SNR: ${"%.2f".format(it)} dB  ") }
                    if (msg.heardCount > 0) append("Heard: ${msg.heardCount}")
                }
                if (meta.isNotBlank()) {
                    Text(text = meta, style = t.monoData, color = c.textSecondary)
                }
            }
        }
    }

    if (showRoomLoginDialog) {
        var pass by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showRoomLoginDialog = false },
            containerColor = c.surface,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = if (isPolish) "Logowanie do ${conversation.title}" else "Room login", style = t.titlePage, color = c.tabNodes)
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text(if (isPolish) "Hasło (puste = gość)" else "Password (blank = guest)") },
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
                Button(
                    onClick = {
                        showRoomLoginDialog = false
                        onLoginRoom(pass)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (isPolish) "Zaloguj" else "Log in", style = t.titleCard)
                }
            }
        }
    }

    if (showScopeSheet) {
        var region by remember { mutableStateOf(conversation.channel?.scopeRegion ?: "") }
        ModalBottomSheet(
            onDismissRequest = { showScopeSheet = false },
            containerColor = c.surface,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = if (isPolish) "Region kanału (Scope)" else "Channel Scope", style = t.titlePage, color = c.accent)
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it },
                    label = { Text(if (isPolish) "np. pl-south (puste = brak)" else "e.g. us-west (blank = none)") },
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
                Button(
                    onClick = {
                        showScopeSheet = false
                        onSetChannelScope(region.trim().ifEmpty { null })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (isPolish) "Zapisz" else "Save", style = t.titleCard)
                }
            }
        }
    }
}

private fun dayLabel(epochSeconds: Long, isPolish: Boolean): String {
    val msgDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(epochSeconds * 1000L))
    val today = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
    return if (msgDay == today) {
        if (isPolish) "Dzisiaj" else "Today"
    } else {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(epochSeconds * 1000L))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationShareSheet(
    selfInfo: SelfInfo?,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
    onSendNow: (String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val context = LocalContext.current

    val hasCompanionLoc = selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)
    val companionCoords = if (hasCompanionLoc) {
        "📍 ${"%.5f".format(Locale.US, selfInfo!!.latitude)}, ${"%.5f".format(Locale.US, selfInfo.longitude)}"
    } else null

    var phoneCoords by remember { mutableStateOf<String?>(null) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    fun queryPhoneGps() {
        val loc = getBestLastKnownLocation(context)
        if (loc != null) {
            phoneCoords = "📍 ${"%.5f".format(Locale.US, loc.latitude)}, ${"%.5f".format(Locale.US, loc.longitude)}"
            gpsStatus = null
        } else {
            gpsStatus = if (isPolish) "Brak aktualnego fixa GPS w telefonie — włącz GPS i spróbuj ponownie." else "No GPS fix available."
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            queryPhoneGps()
        } else {
            gpsStatus = if (isPolish) "Brak zgody na lokalizację GPS." else "Location permission denied."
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
                text = if (isPolish) "Udostępnij lokalizację" else "Share location",
                style = t.titlePage,
                color = c.accent
            )

            // 1. Companion location
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.tabMap) {
                Text(
                    text = if (isPolish) "LOKALIZACJA RADIA COMPANION" else "COMPANION RADIO LOCATION",
                    style = t.labelCaps,
                    color = c.tabMap
                )
                Spacer(Modifier.height(4.dp))
                if (companionCoords != null) {
                    Text(text = companionCoords, style = t.monoData, color = c.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onInsert(companionCoords) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text(if (isPolish) "Wstaw" else "Insert", style = t.titleCard)
                        }
                        Button(
                            onClick = { onSendNow(companionCoords) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.tabMap, contentColor = c.onAccent),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text(if (isPolish) "Wyślij" else "Send", style = t.titleCard)
                        }
                    }
                } else {
                    Text(
                        text = if (isPolish) "Brak ustawionej pozycji na radiu Companion." else "No position set on Companion radio.",
                        style = t.bodySmall,
                        color = c.textSecondary
                    )
                }
            }

            // 2. Phone GPS location
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.accent) {
                Text(
                    text = if (isPolish) "GPS TELEFONU" else "PHONE GPS",
                    style = t.labelCaps,
                    color = c.accent
                )
                Spacer(Modifier.height(4.dp))
                if (phoneCoords != null) {
                    Text(text = phoneCoords!!, style = t.monoData, color = c.ok)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onInsert(phoneCoords!!) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceAlt, contentColor = c.accent),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text(if (isPolish) "Wstaw" else "Insert", style = t.titleCard)
                        }
                        Button(
                            onClick = { onSendNow(phoneCoords!!) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text(if (isPolish) "Wyślij" else "Send", style = t.titleCard)
                        }
                    }
                } else {
                    if (gpsStatus != null) {
                        Text(text = gpsStatus!!, style = t.bodySmall, color = c.warn)
                        Spacer(Modifier.height(6.dp))
                    }
                    Button(
                        onClick = {
                            val fineOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarseOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fineOk || coarseOk) {
                                queryPhoneGps()
                            } else {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text(if (isPolish) "Pobierz z GPS telefonu" else "Get from phone GPS", style = t.titleCard)
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun getBestLastKnownLocation(context: Context): android.location.Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    return providers
        .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
        .maxByOrNull { it.time }
}

@Composable
private fun BranchedArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.6f
        // Stem from left-center splitting into two arrows (top-right and bottom-right)
        drawLine(color, Offset(w * 0.10f, h * 0.50f), Offset(w * 0.45f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.45f, h * 0.50f), Offset(w * 0.85f, h * 0.22f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.45f, h * 0.50f), Offset(w * 0.85f, h * 0.78f), sw, StrokeCap.Round)
        // Arrowheads
        drawLine(color, Offset(w * 0.65f, h * 0.18f), Offset(w * 0.85f, h * 0.22f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.40f), Offset(w * 0.85f, h * 0.22f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.65f, h * 0.82f), Offset(w * 0.85f, h * 0.78f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.60f), Offset(w * 0.85f, h * 0.78f), sw, StrokeCap.Round)
    }
}

@Composable
private fun RetryArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.13f
        val pad = w * 0.16f
        drawArc(
            color = color,
            startAngle = -45f,
            sweepAngle = 275f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        // Arrowhead at top-right (-45 deg)
        val tipX = w * 0.78f
        val tipY = h * 0.24f
        drawLine(color, Offset(tipX - w * 0.18f, tipY + h * 0.02f), Offset(tipX, tipY), sw, StrokeCap.Round)
        drawLine(color, Offset(tipX - w * 0.02f, tipY + h * 0.18f), Offset(tipX, tipY), sw, StrokeCap.Round)
    }
}

private fun extractEchoPaths(msg: MessageEntity): List<String> {
    return (listOf(msg.pathHex) + msg.altPathsJson.split("|"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
}

@Composable
private fun EchoingRepeatersDialog(
    msg: MessageEntity,
    contacts: List<ContactEntity>,
    defaultHashBytes: Int,
    isPolish: Boolean,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val hashSize = if (msg.pathHashBytes in 1..3) msg.pathHashBytes else defaultHashBytes
    val echoPaths = remember(msg.pathHex, msg.altPathsJson) { extractEchoPaths(msg) }
    val totalAck = maxOf(msg.heardCount, echoPaths.size)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPolish) "Usłyszane repeatery" else "Heard repeaters",
                    style = t.titlePage,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = c.ok.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, c.ok.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "$totalAck ack",
                        style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ok,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isPolish) {
                        "Unikalne echa odebrane przez Twojego companiona po nadaniu wiadomości:"
                    } else {
                        "Unique echoes received by your companion after transmitting:"
                    },
                    style = t.bodySmall,
                    color = c.textSecondary
                )

                if (echoPaths.isEmpty()) {
                    Text(
                        text = if (isPolish) {
                            "Brak zapisanych ścieżek RPT dla tej wiadomości (np. wysłana w trybie demo lub przed aktualizacją)."
                        } else {
                            "No RPT echo paths were recorded for this message."
                        },
                        style = t.body,
                        color = c.textDim
                    )
                } else {
                    echoPaths.forEachIndexed { idx, pHex ->
                        val resolved = GeoHelpers.resolveRawPathHops(
                            pathHex = pHex,
                            pathHashBytes = hashSize,
                            allContacts = contacts
                        )
                        val namesLine = if (resolved.isNotEmpty()) {
                            resolved.joinToString(" → ") { (prefix, contact) ->
                                contact?.name ?: (if (isPolish) "Nieznany RPT ($prefix)" else "Unknown RPT ($prefix)")
                            }
                        } else {
                            pHex.uppercase()
                        }
                        val hashesLine = if (resolved.isNotEmpty()) {
                            resolved.joinToString(" > ") { it.first }
                        } else {
                            pHex.uppercase()
                        }
                        val hopLabel = if (resolved.isNotEmpty()) "${resolved.size}h" else "?"

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.surfaceAlt,
                            border = BorderStroke(1.dp, c.border.copy(alpha = 0.8f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. $namesLine",
                                    style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "$hopLabel · ${hashSize}B · $hashesLine",
                                    style = t.monoData,
                                    color = c.accent
                                )
                            }
                        }
                    }

                    if (msg.heardCount > echoPaths.size) {
                        Text(
                            text = if (isPolish) {
                                "Zliczono łącznie ${msg.heardCount} ack; zapisano ${echoPaths.size} unikalnych ścieżek."
                            } else {
                                "Counted $totalAck ack total; ${echoPaths.size} unique paths recorded."
                            },
                            style = t.bodySmall,
                            color = c.textDim
                        )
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

private fun formatShortTime(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val tIdx = iso.indexOf('T')
    if (tIdx < 0 || tIdx + 9 > iso.length) return iso
    return iso.substring(tIdx + 1, tIdx + 9)
}

@Composable
private fun ObserverLookupDialog(
    packetHash: String,
    isLoading: Boolean,
    result: ObserverLookupResult?,
    contacts: List<ContactEntity> = emptyList(),
    isPolish: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var deduplicateObservers by remember(result) { mutableStateOf(true) }
    val contactsByKey = remember(contacts) {
        contacts.associateBy { it.publicKeyHex.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isPolish) "Observerzy pakietu" else "Packet observers",
                    style = t.titlePage,
                    color = c.accent
                )
                Text(
                    text = packetHash,
                    style = t.monoData,
                    color = c.textDim
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = c.accent,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (isPolish) "Sprawdzanie observerów..." else "Checking observers...",
                                style = t.body,
                                color = c.textSecondary
                            )
                        }
                    }

                    result is ObserverLookupResult.Success -> {
                        val data = result.data
                        val displayRows = remember(data.observations, deduplicateObservers) {
                            if (!deduplicateObservers) {
                                data.observations.map { it to 1 }
                            } else {
                                data.observations
                                    .groupBy { (it.observerId?.takeIf { id -> id.isNotBlank() } ?: it.observerName).lowercase() }
                                    .values
                                    .map { group ->
                                        val best = group.maxWithOrNull(
                                            compareBy<com.cairn.meshcore.data.network.ObserverEntry> { it.snr ?: Double.NEGATIVE_INFINITY }
                                                .thenBy { it.rssi ?: Double.NEGATIVE_INFINITY }
                                        ) ?: group.first()
                                        best to group.size
                                    }
                                    .sortedByDescending { (entry, _) -> entry.snr ?: Double.NEGATIVE_INFINITY }
                            }
                        }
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isPolish) {
                                            "Unikalni observerzy: ${data.uniqueObserverCount}"
                                        } else {
                                            "Unique observers: ${data.uniqueObserverCount}"
                                        },
                                        style = t.titleCard,
                                        color = if (data.uniqueObserverCount > 0) c.ok else c.textSecondary
                                    )
                                    data.scopeName?.let { sc ->
                                        Text(
                                            text = sc,
                                            style = t.monoData,
                                            color = c.accent
                                        )
                                    }
                                }
                                Text(
                                    text = if (isPolish) {
                                        "Raporty: ${data.observationCount} · RPT w trasach: ${data.uniqueRepeaterCount}"
                                    } else {
                                        "Reports: ${data.observationCount} · Path RPTs: ${data.uniqueRepeaterCount}"
                                    },
                                    style = t.monoData,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = buildString {
                                        append(if (isPolish) "Źródło: " else "Source: ")
                                        append(data.sourceLabel)
                                        if (data.usedFallback) append(if (isPolish) " (fallback)" else " (fallback)")
                                    },
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                                formatShortTime(data.firstSeen)?.let { fs ->
                                    Text(
                                        text = (if (isPolish) "Pierwszy odbiór (UTC): " else "First seen (UTC): ") + fs,
                                        style = t.monoData,
                                        color = c.textDim
                                    )
                                }
                            }
                        }

                        if (data.observations.size > data.uniqueObserverCount && data.uniqueObserverCount > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(CairnRadii.xs),
                                    color = if (deduplicateObservers) c.accentSoft else c.surfaceAlt,
                                    border = BorderStroke(1.dp, if (deduplicateObservers) c.accent else c.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CairnRadii.xs))
                                        .clickable { deduplicateObservers = true }
                                ) {
                                    Text(
                                        text = if (isPolish) {
                                            "Unikalni (${data.uniqueObserverCount})"
                                        } else {
                                            "Unique (${data.uniqueObserverCount})"
                                        },
                                        style = t.monoData,
                                        color = if (deduplicateObservers) c.accent else c.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(CairnRadii.xs),
                                    color = if (!deduplicateObservers) c.accentSoft else c.surfaceAlt,
                                    border = BorderStroke(1.dp, if (!deduplicateObservers) c.accent else c.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CairnRadii.xs))
                                        .clickable { deduplicateObservers = false }
                                ) {
                                    Text(
                                        text = if (isPolish) {
                                            "Wszystkie (${data.observations.size})"
                                        } else {
                                            "All (${data.observations.size})"
                                        },
                                        style = t.monoData,
                                        color = if (!deduplicateObservers) c.accent else c.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (data.observations.isEmpty()) {
                            Text(
                                text = if (isPolish) {
                                    "Pakiet istnieje, ale brak szczegółowej listy observerów."
                                } else {
                                    "Packet found, but no detailed observer rows were returned."
                                },
                                style = t.bodySmall,
                                color = c.textSecondary
                            )
                        } else {
                            displayRows.forEach { (obs, repeatCount) ->
                                val resolvedPathDisplay = remember(obs, contactsByKey) {
                                    when {
                                        obs.pathHashes.isNotEmpty() -> {
                                            obs.pathHashes.mapIndexed { idx, h ->
                                                val key = obs.resolvedPubKeys.getOrNull(idx)
                                                val matchedName = key?.let { contactsByKey[it]?.name }
                                                    ?: contacts.firstOrNull {
                                                        it.publicKeyHex.startsWith(h, ignoreCase = true)
                                                    }?.name
                                                matchedName ?: h
                                            }.joinToString(" > ")
                                        }
                                        else -> obs.pathSummary
                                    }
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(CairnRadii.sm),
                                    color = c.surfaceAlt,
                                    border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = obs.observerName,
                                                style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (repeatCount > 1) {
                                                    Text(
                                                        text = "×$repeatCount",
                                                        style = t.monoData,
                                                        color = c.warn
                                                    )
                                                }
                                                obs.observerIata?.let { iata ->
                                                    Text(
                                                        text = iata,
                                                        style = t.monoData,
                                                        color = c.accent
                                                    )
                                                }
                                            }
                                        }
                                        val metrics = buildList {
                                            obs.rssi?.let { add("RSSI ${if (it % 1.0 == 0.0) it.toInt() else it} dBm") }
                                            obs.snr?.let { add("SNR ${if (it % 1.0 == 0.0) it.toInt() else it} dB") }
                                            formatShortTime(obs.timestamp)?.let { add(it) }
                                        }
                                        if (metrics.isNotEmpty()) {
                                            Text(
                                                text = metrics.joinToString(" · "),
                                                style = t.monoData,
                                                color = c.textSecondary
                                            )
                                        }
                                        resolvedPathDisplay?.let { path ->
                                            Text(
                                                text = path,
                                                style = t.monoData,
                                                color = c.tabMap
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    result is ObserverLookupResult.NotFound -> {
                        Text(
                            text = if (isPolish) {
                                "Nie znaleziono tego pakietu w sprawdzonych źródłach."
                            } else {
                                "This packet was not found in the checked sources."
                            },
                            style = t.body,
                            color = c.textPrimary
                        )
                        if (result.checkedSources.isNotEmpty()) {
                            Text(
                                text = (if (isPolish) "Sprawdzono: " else "Checked: ") +
                                    result.checkedSources.joinToString(", "),
                                style = t.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }

                    result is ObserverLookupResult.Error -> {
                        Text(
                            text = if (isPolish) "Błąd sprawdzania observerów." else "Failed to check observers.",
                            style = t.body.copy(fontWeight = FontWeight.SemiBold),
                            color = c.danger
                        )
                        Text(
                            text = result.message,
                            style = t.monoData,
                            color = c.textSecondary
                        )
                        if (result.checkedSources.isNotEmpty()) {
                            Text(
                                text = (if (isPolish) "Sprawdzono: " else "Checked: ") +
                                    result.checkedSources.joinToString(", "),
                                style = t.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (!isLoading) {
                TextButton(onClick = onRetry) {
                    Text(if (isPolish) "Odśwież" else "Retry", color = c.textSecondary)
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
