package com.novelrealm.mobile.feature.reader.quote.creation

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.feature.reader.overlay.ScrimmedSheet
import com.novelrealm.mobile.feature.reader.page.CoverPageEffect
import com.novelrealm.mobile.feature.reader.page.ReaderChromeState
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteComposerSheet

/** The quote of a passage, asked from its thread: the sheet that frames it, then the confirmation once it is saved. */
@Composable
internal fun BoxScope.QuotePanel(
    uiState: ChapterQuoteUiState,
    chrome: ReaderChromeState,
    onAction: (ChapterQuoteAction) -> Unit,
) {
    val composing = uiState.blockIndex != null

    CoverPageEffect(covering = composing, chrome = chrome)
    ScrimmedSheet(visible = composing, onDismiss = { onAction(ChapterQuoteAction.Cancel) }) {
        QuoteComposerSheet(uiState = uiState, onAction = onAction)
    }

    QuoteConfirmationBanner(
        message = uiState.confirmation,
        onExpire = { onAction(ChapterQuoteAction.ConfirmationShown) },
    )
}
