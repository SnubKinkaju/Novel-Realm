package com.novelrealm.mobile.core.designsystem.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/** Per-instance emphasis and wrapping. The role supplies typography and heading semantics. */
data class NrTextOptions(
    val color: Color = Color.Unspecified,
    val maxLines: Int = Int.MAX_VALUE,
    val overflow: TextOverflow = TextOverflow.Clip,
    val minLines: Int = 1,
    val fontWeight: FontWeight? = null,
    val fontStyle: FontStyle? = null,
    val textAlign: TextAlign? = null,
    val onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    val style: TextStyle? = null,
)
