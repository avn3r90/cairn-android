package com.cairn.meshcore.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors

@Composable
fun CairnCard(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    accentOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalCairnColors.current
    val activeColor = accentOverride ?: c.accent
    val bg = if (isActive) activeColor.copy(alpha = 0.14f) else c.surface
    val borderColor = if (isActive) activeColor else c.border
    val borderWidth = if (isActive) maxOf(c.borderWidth, 1.5.dp) else c.borderWidth

    val clickableMod = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = clickableMod,
        shape = RoundedCornerShape(CairnRadii.md),
        color = bg,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            content = content
        )
    }
}
