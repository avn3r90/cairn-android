package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.chat.ChatHelpers
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

@Composable
fun QuickRepliesScreen(
    currentReplies: List<String>,
    isPolish: Boolean,
    onSave: (List<String>) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val list = remember(currentReplies) {
        mutableStateListOf<String>().apply {
            addAll(currentReplies.take(10))
            while (size < 10) add("")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(list) { idx, item ->
            OutlinedTextField(
                value = item,
                onValueChange = { next ->
                    if (next.toByteArray(Charsets.UTF_8).size <= 32) {
                        list[idx] = next
                    }
                },
                label = { Text("#${idx + 1}", style = t.monoData) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = { onSave(list.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isPolish) "Zapisz szybkie odpowiedzi" else "Save quick replies", style = t.titleCard)
            }
        }
        item {
            Button(
                onClick = {
                    val defaults = if (isPolish) ChatHelpers.defaultQuickRepliesPl else ChatHelpers.defaultQuickRepliesEn
                    list.clear()
                    list.addAll(defaults)
                    onSave(defaults)
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.surface, contentColor = c.warn),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isPolish) "Przywróć domyślne" else "Reset to defaults", style = t.titleCard)
            }
        }
    }
}
