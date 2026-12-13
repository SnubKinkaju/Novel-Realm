package com.novelrealm.mobile.feature.reader.quote.toolbar

import android.content.ClipData
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteAction
import com.novelrealm.mobile.feature.reader.quote.handles.SelectionHandleDiameter
import com.novelrealm.mobile.feature.reader.quote.handles.SelectionViewportState
import com.novelrealm.mobile.feature.reader.quote.selection.MAX_QUOTE_LENGTH
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteBoundary
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val ToolbarGap = NrSpace.md
private val ClearanceBelowCaret = SelectionHandleDiameter + ToolbarGap

private val ToolbarEdgeMargin = NrSpace.md

private const val HIDDEN_SCALE = 0.8f

private val GrowUpwards = TransformOrigin(0.5f, 1f)
private val GrowDownwards = TransformOrigin(0.5f, 0f)

@Composable
internal fun NrAppearance.QuoteToolbar(viewport: SelectionViewportState, showComments: Boolean,
    onComment: (Int) -> Unit) {
    val quote = viewport.quote
    val range = quote.drawn ?: return
    val text = remember(range, quote) { range.textIn(quote.blocks) }
    val length = text.trim(Character::isWhitespace).length
    val visible = quote.active && viewport.drag == null
    val spatial = quote.motion.level.decorated
    val motion = remember { ToolbarMotion() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val spacing = with(LocalDensity.current) {
        ToolbarSpacing(ToolbarGap.toPx(), ClearanceBelowCaret.toPx(), ToolbarEdgeMargin.toPx())
    }

    LaunchedEffect(visible, spatial) { motion.show(visible, spatial) }
    LaunchedEffect(viewport, spacing, spatial) {
        val placements = snapshotFlow { viewport.placement(size, spacing) }.filterNotNull()
        motion.follow(placements, { viewport.shift }, spatial)
    }

    if (!visible) return

    val compact = with(LocalDensity.current) { viewport.bounds.width.toDp() < NrSize.twoLineRow * 5 * fontScale }
    Box(
        Modifier
            .offset { (motion.position.value - Offset(0f, viewport.shift)).round() }
            .onSizeChanged { size = it }
            .graphicsLayer {
                val shown = motion.appearance.value
                alpha = shown.coerceIn(0f, 1f)
                scaleX = HIDDEN_SCALE + (1f - HIDDEN_SCALE) * shown
                scaleY = scaleX
                transformOrigin = if (motion.above) GrowUpwards else GrowDownwards
            },
    ) {
        ToolbarPill(
            actions = toolbarActions(viewport, text, showComments, onComment),
            notice = toolbarNotice(quote.uiState.error, length),
            compact = compact,
            owner = this@QuoteToolbar,
        )
    }
}

@Composable
private fun toolbarActions(
    viewport: SelectionViewportState,
    text: String,
    showComments: Boolean,
    onComment: (Int) -> Unit,
): ToolbarActions {
    val quote = viewport.quote
    val range = quote.drawn
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val passageLabel = stringResource(R.string.reader_quote_toolbar_passage_label)
    val length = text.trim(Character::isWhitespace).length
    val block = range?.start?.block?.takeIf { showComments && it == range.end.block }

    return ToolbarActions(
        citeStatus = when {
            quote.uiState.isSaving -> NrButtonStatus.Loading
            length in 1..MAX_QUOTE_LENGTH -> NrButtonStatus.Ready
            else -> NrButtonStatus.Disabled
        },
        onCite = {
            quote.motion.launch = viewport.center()
            quote.onAction(ChapterQuoteAction.Save)
        },
        onCopy = {
            scope.launch {
                clipboard.setClipEntry(ClipData.newPlainText(passageLabel, text).toClipEntry())
                quote.clear()
            }
        },
        onComment = block?.let { { onComment(it) } },
        onCard = range?.let { drawn -> { quote.createCard(text, drawn) } }.takeIf { length > 0 },
        cardStatus = if (text.length <= MAX_QUOTE_LENGTH) NrButtonStatus.Ready else NrButtonStatus.Disabled,
    )
}

private fun SelectionViewportState.placement(size: IntSize, spacing: ToolbarSpacing): ToolbarPlacement? {
    val start = handle(QuoteBoundary.START)?.caret
    val end = handle(QuoteBoundary.END)?.caret

    return if (start == null || end == null) null else spacing.place(start, end, bounds.size, size)
}
