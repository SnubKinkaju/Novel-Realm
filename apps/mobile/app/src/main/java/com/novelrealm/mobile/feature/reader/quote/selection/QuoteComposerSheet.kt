package com.novelrealm.mobile.ui.reader.quote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The longest quote, which must stay equal to the limit of `PassageAnnotation` on the server. */
private const val MAX_QUOTE_LENGTH = 500

private const val TITLE = "CRÉER UNE CITATION"
private const val SENTENCES_HINT = "Touche une phrase, ou tire les poignées pour couper au mot près."
private const val HANDLES_HINT = "Tire les poignées pour ne garder qu'une partie du passage."
private const val WHOLE_BLOCK_LABEL = "Tout le paragraphe"
private const val TOO_LONG_MESSAGE = "Sélection trop longue — resserre-la avec les poignées."

private const val HANDLE_ALPHA = 0.35f
private const val PILL_CORNER_PERCENT = 50

private val SheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

/**
 * The sheet that creates a quote from a block: the reader frames the passage, and the quote is saved as the block and
 * the bounds in it, which lets it survive a reformatting of the source.
 */
@Composable
fun QuoteComposerSheet(
    state: ChapterQuoteUiState,
    onConfirm: (startOffset: Int, endOffset: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val blockText = state.blockText
    val sentences = remember(blockText) { splitSentences(blockText) }
    var selection by remember(blockText) { mutableStateOf(QuoteSelection.wholeBlock(blockText.length)) }
    val selected = blockText.substring(selection.start, selection.end).trim()
    val tooLong = selected.length > MAX_QUOTE_LENGTH

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = SheetShape,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            // Absorbs the taps: the reader toggles its bars on any tap that reaches the page.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 16.dp),
        ) {
            QuoteSheetIntro(hint = if (sentences.size > 1) SENTENCES_HINT else HANDLES_HINT)

            Spacer(Modifier.height(14.dp))
            SelectableBlock(
                blockText = blockText,
                sentences = sentences,
                selection = selection,
                onSelectionChange = { changed -> selection = changed },
            )

            Spacer(Modifier.height(12.dp))
            SelectionSummary(
                length = selected.length,
                tooLong = tooLong,
                wholeBlock = selection.isWholeBlock(blockText.length),
                onSelectWholeBlock = { selection = QuoteSelection.wholeBlock(blockText.length) },
            )

            state.error?.let { message -> QuoteMessage(message) }

            if (tooLong) QuoteMessage(TOO_LONG_MESSAGE)

            Spacer(Modifier.height(14.dp))
            QuoteActions(
                canConfirm = !state.isSaving && !tooLong && selected.isNotEmpty(),
                saving = state.isSaving,
                onConfirm = { onConfirm(selection.start, selection.end) },
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun QuoteSheetIntro(hint: String) {
    Column {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = TITLE,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SelectionSummary(length: Int, tooLong: Boolean, wholeBlock: Boolean, onSelectWholeBlock: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$length / $MAX_QUOTE_LENGTH",
            style = MaterialTheme.typography.labelSmall,
            color = if (tooLong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )

        if (!wholeBlock) SheetTextButton(label = WHOLE_BLOCK_LABEL, onClick = onSelectWholeBlock)
    }
}

@Composable
private fun QuoteMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = 8.dp),
    )
}
