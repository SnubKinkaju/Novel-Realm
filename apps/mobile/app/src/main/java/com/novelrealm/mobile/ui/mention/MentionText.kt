package com.novelrealm.mobile.ui.mention

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.mobile.data.remote.dto.discussion.MentionDto

private const val USER_LINK_TAG_PREFIX = "user:"

@Immutable
data class MentionedText(val body: String, val mentions: List<MentionDto>)

@Composable
fun MentionText(
    text: MentionedText,
    style: TextStyle,
    modifier: Modifier = Modifier,
    onMentionClick: ((Long) -> Unit)? = null,
) {
    val accent = MaterialTheme.colorScheme.primary
    val annotated = remember(text, accent, onMentionClick) {
        annotateMentions(text, accent, onMentionClick)
    }

    Text(text = annotated, style = style, modifier = modifier)
}

private fun annotateMentions(
    text: MentionedText,
    accent: Color,
    onMentionClick: ((Long) -> Unit)?,
): AnnotatedString {
    val mentionStyle = SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)

    return buildAnnotatedString {
        append(text.body)
        findMentionSpans(text.body, text.mentions).forEach { span ->
            if (onMentionClick == null) {
                addStyle(mentionStyle, span.start, span.end)
            } else {
                val link = LinkAnnotation.Clickable(
                    tag = USER_LINK_TAG_PREFIX + span.userId,
                    styles = TextLinkStyles(style = mentionStyle),
                    linkInteractionListener = { onMentionClick(span.userId) },
                )

                addLink(link, span.start, span.end)
            }
        }
    }
}
