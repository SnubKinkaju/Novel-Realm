package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel

/**
 * The passage messages of the chapter that lost their passage, counted at its end, right before the discussion: they
 * are messages, and they can no longer sit in the text, which is precisely what they lost.
 */
@Composable
internal fun ColumnScope.OrphanedCommentsPanel(
    chapterId: Long,
    foreground: Color,
    modifier: Modifier = Modifier,
    viewModel: PassageSocialViewModel = viewModel(
        key = passagesKey(chapterId),
        factory = PassageSocialViewModel.factory(chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.orphanedComments > 0) {
        OrphanedCommentsNote(count = uiState.orphanedComments, foreground = foreground, modifier = modifier)
        Spacer(Modifier.height(18.dp))
    }
}

/**
 * A passage message hangs on the fingerprint of the text it comments: once a chapter is ingested again with that text
 * changed, the server sets the message aside. Counting them is the minimum, since silence would suggest they were
 * deleted; showing them would require saying what they are about, which is exactly what was lost.
 */
@Composable
private fun OrphanedCommentsNote(
    count: Long,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = Icons.Outlined.LinkOff,
            contentDescription = null,
            tint = foreground.copy(alpha = 0.35f),
            // The padding comes before the size: the other way round would crop the icon instead of shifting it.
            modifier = Modifier.padding(top = 1.dp).size(15.dp),
        )

        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = if (count > 1) "$count messages ont perdu leur passage" else "1 message a perdu son passage",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.5f),
            )

            Spacer(Modifier.height(2.dp))
            Text(
                text = "Le texte qu'ils commentaient n'est plus dans ce chapitre.",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.32f),
            )
        }
    }
}
