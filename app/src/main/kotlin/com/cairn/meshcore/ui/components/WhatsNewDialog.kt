package com.cairn.meshcore.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

data class ChangelogSection(
    val heading: String,
    val items: List<String>
)

data class WhatsNewEntry(
    val versionLabel: String,
    val dateLabel: String?,
    val sections: List<ChangelogSection>
)

fun parseLatestWhatsNew(
    changelogMarkdown: String,
    fallbackVersion: String
): WhatsNewEntry? {
    val lines = changelogMarkdown.lines()
    val startIdx = lines.indexOfFirst { it.startsWith("## [") }
    if (startIdx < 0) return null

    val headerLine = lines[startIdx].removePrefix("## ").trim()
    val versionMatch = Regex("""\[([^]]+)]""").find(headerLine)
    val versionLabel = versionMatch?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { fallbackVersion }
    val dateLabel = headerLine
        .substringAfter(" - ", missingDelimiterValue = "")
        .trim()
        .takeIf { it.isNotEmpty() }

    val endIdx = lines.drop(startIdx + 1)
        .indexOfFirst { it.startsWith("## [") }
        .let { if (it < 0) lines.size else startIdx + 1 + it }

    val sections = mutableListOf<ChangelogSection>()
    var currentHeading = ""
    var currentItems = mutableListOf<String>()

    fun flushSection() {
        if (currentItems.isNotEmpty()) {
            sections.add(ChangelogSection(heading = currentHeading, items = currentItems.toList()))
            currentItems = mutableListOf()
        }
    }

    for (rawLine in lines.subList(startIdx + 1, endIdx)) {
        val line = rawLine.trim()
        when {
            line.isEmpty() -> continue
            line.startsWith("### ") -> {
                flushSection()
                currentHeading = line.removePrefix("### ").trim()
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                currentItems.add(line.drop(2).trim())
            }
            currentItems.isNotEmpty() -> {
                val prev = currentItems.removeAt(currentItems.lastIndex)
                currentItems.add("$prev $line")
            }
            else -> {
                currentItems.add(line)
            }
        }
    }
    flushSection()

    if (sections.isEmpty()) return null
    return WhatsNewEntry(
        versionLabel = versionLabel,
        dateLabel = dateLabel,
        sections = sections
    )
}

private fun buildInlineChangelogText(
    raw: String,
    accentColor: Color,
    codeBgColor: Color,
    strongColor: Color
): AnnotatedString {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(raw)) {
            if (match.range.first > cursor) {
                append(raw.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                    val inner = token.substring(2, token.length - 2)
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = strongColor
                        ),
                        start,
                        length
                    )
                }
                token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                    val inner = token.substring(1, token.length - 1)
                    val start = length
                    append(" $inner ")
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = accentColor,
                            background = codeBgColor
                        ),
                        start,
                        length
                    )
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            append(raw.substring(cursor))
        }
    }
}

@Composable
fun WhatsNewDialog(
    entry: WhatsNewEntry,
    isPolish: Boolean,
    onDismiss: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(CairnRadii.lg),
            color = c.surface,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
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
                            text = if (isPolish) "Co nowego" else "What's new",
                            style = t.titlePage,
                            color = c.textPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.sm),
                            color = c.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "v${entry.versionLabel}",
                                style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    entry.dateLabel?.let { date ->
                        Text(
                            text = if (isPolish) "Wydanie z $date" else "Released $date",
                            style = t.monoData,
                            color = c.textDim
                        )
                    }
                }

                HorizontalDivider(color = c.border)

                // Scrollable structured sections
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    entry.sections.forEach { section ->
                        val sectionColor = when {
                            section.heading.contains("Dodano", ignoreCase = true) ||
                                section.heading.contains("Added", ignoreCase = true) -> c.ok
                            section.heading.contains("Napraw", ignoreCase = true) ||
                                section.heading.contains("Fixed", ignoreCase = true) -> c.warn
                            section.heading.contains("Usun", ignoreCase = true) ||
                                section.heading.contains("Removed", ignoreCase = true) -> c.danger
                            else -> c.accent
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(CairnRadii.md),
                            color = c.surfaceAlt,
                            border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (section.heading.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(CairnRadii.sm),
                                        color = sectionColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = section.heading.uppercase(),
                                            style = t.labelCaps.copy(fontWeight = FontWeight.SemiBold),
                                            color = sectionColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                section.items.forEach { itemText ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 7.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(sectionColor)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = buildInlineChangelogText(
                                                raw = itemText,
                                                accentColor = c.accent,
                                                codeBgColor = c.surface.copy(alpha = 0.9f),
                                                strongColor = c.textPrimary
                                            ),
                                            style = t.body.copy(
                                                fontSize = 13.5.sp,
                                                lineHeight = 20.sp
                                            ),
                                            color = c.textSecondary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = c.border)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(CairnRadii.sm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent,
                            contentColor = c.onAccent
                        )
                    ) {
                        Text(
                            text = if (isPolish) "Rozumiem" else "Got it",
                            style = t.titleCard,
                            color = c.onAccent
                        )
                    }
                }
            }
        }
    }
}
