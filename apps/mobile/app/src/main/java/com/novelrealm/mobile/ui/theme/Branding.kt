package com.novelrealm.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private const val WORDMARK_FIRST_PART = "Novel"
private const val WORDMARK_SECOND_PART = "Realm"

@Composable
fun NovelRealmWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    Text(
        modifier = modifier,
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) { append(WORDMARK_FIRST_PART) }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append(WORDMARK_SECOND_PART) }
        },
        style = style.copy(fontWeight = FontWeight.Bold),
    )
}
