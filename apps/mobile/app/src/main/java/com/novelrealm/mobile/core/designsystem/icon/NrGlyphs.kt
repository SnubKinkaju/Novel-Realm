package com.novelrealm.mobile.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private const val VIEWPORT = 24f
private const val STROKE = 2f

/** The glyphs the Material set lacks, drawn on its 24 grid with its 2 stroke, tinted like any icon. */
object NrGlyphs {
    /** An envelope with a plus, the button that starts a conversation. */
    val NewMessage: ImageVector by lazy {
        strokeGlyph("NewMessage", "M21 12.5V18a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2h8",
            "M3 7l9 6 4-2.7", "M19 2v6M16 5h6")
    }
}

private fun strokeGlyph(name: String, vararg paths: String): ImageVector {
    val builder = ImageVector.Builder(name, VIEWPORT.dp, VIEWPORT.dp, VIEWPORT, VIEWPORT)

    paths.forEach { path ->
        builder.addPath(PathParser().parsePathString(path).toNodes(), stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }

    return builder.build()
}
