package com.cairn.meshcore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.ui.i18n.LocalCairnStrings
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

enum class CairnTab {
    HOME, CHATS, NODES, MAP, SETTINGS
}

@Composable
fun tabColorFor(tab: CairnTab): Color {
    val c = LocalCairnColors.current
    return when (tab) {
        CairnTab.HOME -> c.tabHome
        CairnTab.CHATS -> c.tabChats
        CairnTab.NODES -> c.tabNodes
        CairnTab.MAP -> c.tabMap
        CairnTab.SETTINGS -> c.tabSettings
    }
}

@Composable
fun tabIconFor(tab: CairnTab): ImageVector = when (tab) {
    CairnTab.HOME -> CairnIcons.Home
    CairnTab.CHATS -> CairnIcons.Chat
    CairnTab.NODES -> CairnIcons.Nodes
    CairnTab.MAP -> CairnIcons.MapGps
    CairnTab.SETTINGS -> CairnIcons.Settings
}

@Composable
fun tabLabelFor(tab: CairnTab): String {
    val s = LocalCairnStrings.current
    return when (tab) {
        CairnTab.HOME -> s.navHome
        CairnTab.CHATS -> s.navChats
        CairnTab.NODES -> s.navNodes
        CairnTab.MAP -> s.navMap
        CairnTab.SETTINGS -> s.navSettings
    }
}

@Composable
fun CairnBottomBar(
    selectedTab: CairnTab,
    unreadCount: Int,
    newAdvertsCount: Int,
    onSelect: (CairnTab) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.navBarBg)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.border)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CairnTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val activeColor = tabColorFor(tab)
                val badgeText = if (tab == CairnTab.CHATS && unreadCount > 0) {
                    if (unreadCount > 99) "99+" else unreadCount.toString()
                } else null
                val showNodesDot = tab == CairnTab.NODES && newAdvertsCount > 0

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.sm))
                                .background(if (selected) activeColor.copy(alpha = 0.16f) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tabIconFor(tab),
                                contentDescription = tabLabelFor(tab),
                                tint = if (selected) activeColor else c.textDim,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tabLabelFor(tab),
                            style = t.bodySmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) activeColor else c.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (badgeText != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 8.dp)
                                .clip(RoundedCornerShape(CairnRadii.pill))
                                .background(c.danger)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = t.monoData.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    } else if (showNodesDot) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 12.dp)
                                .size(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(c.magenta)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CairnNavigationRail(
    selectedTab: CairnTab,
    unreadCount: Int,
    newAdvertsCount: Int,
    onSelect: (CairnTab) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(78.dp)
                .fillMaxHeight()
                .background(c.navBarBg)
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CairnTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val activeColor = tabColorFor(tab)
                val badgeText = if (tab == CairnTab.CHATS && unreadCount > 0) {
                    if (unreadCount > 99) "99+" else unreadCount.toString()
                } else null
                val showNodesDot = tab == CairnTab.NODES && newAdvertsCount > 0

                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 56.dp)
                        .clip(RoundedCornerShape(CairnRadii.md))
                        .background(if (selected) activeColor.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = tabIconFor(tab),
                            contentDescription = tabLabelFor(tab),
                            tint = if (selected) activeColor else c.textDim,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tabLabelFor(tab),
                            style = t.bodySmall.copy(fontSize = 10.sp),
                            color = if (selected) activeColor else c.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (badgeText != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(CairnRadii.pill))
                                .background(c.danger)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = t.monoData.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    } else if (showNodesDot) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 8.dp)
                                .size(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(c.magenta)
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(c.border)
        )
    }
}
