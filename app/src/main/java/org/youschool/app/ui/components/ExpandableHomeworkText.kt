package org.youschool.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class HomeworkUrlMatch(
    val start: Int,
    val endExclusive: Int,
    val url: String
)

private val HOMEWORK_URL_REGEX = Regex("""(?i)\b(?:https?://|www\.)[^\s<>\[\]{}"']+""")

internal fun findHomeworkUrls(text: String): List<HomeworkUrlMatch> {
    if (text.isBlank()) return emptyList()
    return HOMEWORK_URL_REGEX.findAll(text).mapNotNull { match ->
        var raw = match.value
        var end = match.range.last + 1

        // Strip trailing punctuation like '.', ',', ';', ':', '!', '?', or unmatched ')'
        while (raw.isNotEmpty()) {
            val last = raw.last()
            val shouldTrim = when (last) {
                '.', ',', ';', ':', '!', '?' -> true
                ')' -> raw.count { it == '(' } < raw.count { it == ')' }
                else -> false
            }
            if (shouldTrim) {
                raw = raw.dropLast(1)
                end--
            } else {
                break
            }
        }

        if (raw.isBlank()) return@mapNotNull null
        val resolved = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
        HomeworkUrlMatch(start = match.range.first, endExclusive = end, url = resolved)
    }.toList()
}

internal fun buildHomeworkAnnotatedString(
    text: String,
    linkColor: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString {
    val matches = findHomeworkUrls(text)
    if (matches.isEmpty()) return AnnotatedString(text)

    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
        )
    )

    return buildAnnotatedString {
        append(text)
        for (match in matches) {
            addLink(
                url = LinkAnnotation.Url(
                    url = match.url,
                    styles = linkStyles,
                    linkInteractionListener = { onOpenUrl(match.url) }
                ),
                start = match.start,
                end = match.endExclusive
            )
        }
    }
}

@Composable
fun ExpandableHomeworkText(
    text: String,
    isDone: Boolean,
    modifier: Modifier = Modifier,
    maxCollapsedLines: Int = 3,
    isExpanded: Boolean? = null,
    onToggleExpand: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var localIsExpanded by remember { mutableStateOf(false) }
    val effectiveExpanded = isExpanded ?: localIsExpanded
    var hasOverflow by remember { mutableStateOf(false) }

    val isLongText = remember(text) {
        text.length > 90 || text.count { it == '\n' } >= 2
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val linkColor = if (isDone) primaryColor.copy(alpha = 0.75f) else primaryColor
    val annotatedText = remember(text, linkColor, context) {
        buildHomeworkAnnotatedString(text, linkColor) { url ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = modifier.animateContentSize()) {
        SelectionContainer {
            Text(
                text = annotatedText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isDone) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = if (effectiveExpanded) Int.MAX_VALUE else maxCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { textLayoutResult ->
                    if (!effectiveExpanded) {
                        hasOverflow = textLayoutResult.hasVisualOverflow || isLongText
                    }
                }
            )
        }

        if (hasOverflow || isLongText || effectiveExpanded) {
            val interactionSource = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        if (onToggleExpand != null) {
                            onToggleExpand()
                        } else {
                            localIsExpanded = !localIsExpanded
                        }
                    }
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (effectiveExpanded) "Свернуть" else "Развернуть",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (effectiveExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (effectiveExpanded) "Свернуть" else "Развернуть",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
