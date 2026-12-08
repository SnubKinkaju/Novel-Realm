package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.layout.onPlaced
import com.novelrealm.mobile.feature.reader.quote.highlight.selectionHighlight
import com.novelrealm.mobile.feature.reader.style.ReaderStyle

@Composable
internal fun SelectableBlockText(
    text: String,
    selection: ParagraphSelection,
    style: ReaderStyle,
    modifier: Modifier = Modifier,
) {
    val highlight = style.appearance.colors.accentFill

    BasicText(
        text = text,
        style = style.textStyle.copy(color = style.foreground),
        onTextLayout = selection.onTextLayout,
        modifier = modifier
            .onPlaced(selection.onPlaced)
            .onLayoutRectChanged(callback = selection.onMoved)
            .selectionHighlight(selection.highlight, highlight),
    )
}
