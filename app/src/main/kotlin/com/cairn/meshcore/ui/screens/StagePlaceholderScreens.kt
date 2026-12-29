package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@Composable
fun ChatsPreviewScreen(
    channels: List<ChannelEntity>,
    messages: List<MessageEntity>
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            CairnCard(modifier = Modifier.fillMaxWidth(), isActive = true, accentOverride = c.tabChats) {
                Text(text = s.stage2Pending, style = t.body, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Zsynchronizowane kanały: ${channels.size} · Wiadomości w kolejce: ${messages.size}",
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }
        items(messages) { msg ->
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (msg.isChannel) "#Kanał (${msg.conversationKey})" else "DM (${msg.conversationKey})",
                    style = t.labelCaps,
                    color = c.tabChats
                )
                Spacer(Modifier.height(2.dp))
                Text(text = msg.text, style = t.body, color = c.textPrimary)
            }
        }
    }
}

@Composable
fun NodesPreviewScreen(
    contacts: List<ContactEntity>,
    packets: List<PacketLogEntity>
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(contacts, key = { it.publicKeyHex }) { node ->
            val typeLabel = ContactType.fromCode(node.typeCode).name
            CairnCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = node.name, style = t.titleCard, color = c.textPrimary)
                    Text(text = typeLabel, style = t.monoData, color = c.tabNodes)
                }
                Text(
                    text = "${node.prefixHex} · ${if (node.outPathLen == 0xFF) "Flood" else "${node.outPathLen and 63} hops"}",
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }
        if (packets.isNotEmpty()) {
            item {
                Text(text = "Ostatnie pakiety (${packets.size})", style = t.labelCaps, color = c.warn)
            }
            items(packets.take(15)) { p ->
                CairnCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = p.summary, style = t.monoData, color = c.warn)
                        Text(text = "RSSI ${p.rssiDbm} · SNR ${"%.2f".format(p.snrDb)}", style = t.monoData, color = c.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun MapPlaceholderScreen(contacts: List<ContactEntity>) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val s = LocalCairnStrings.current
    val withGeo = contacts.count { it.latitude != null && it.longitude != null }

    Column(
        modifier = Modifier.fillMaxSize().background(c.background).then(Modifier),
        verticalArrangement = Arrangement.Center
    ) {
        CairnCard(
            modifier = Modifier.fillMaxWidth(),
            isActive = true,
            accentOverride = c.tabMap
        ) {
            Text(text = s.stage3Pending, style = t.body, color = c.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(text = "Węzły z pozycją GPS: $withGeo / ${contacts.size}", style = t.monoData, color = c.tabMap)
        }
    }
}
