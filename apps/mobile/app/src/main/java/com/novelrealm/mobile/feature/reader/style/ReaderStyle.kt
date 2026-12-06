package com.novelrealm.mobile.feature.reader.style

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.data.preferences.ReaderFont
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private val LightBackground = Color(0xFFFDFDFD)
private val LightText = Color(0xFF1A1A1E)
private val SepiaBackground = Color(0xFFF4ECD8)
private val SepiaText = Color(0xFF433422)
private val DarkBackground = Color(0xFF17171B)
private val DarkText = Color(0xFFD6D6DB)
private val OledBackground = Color(0xFF000000)
private val OledText = Color(0xFFBFBFC6)

private val PreviewShape = NrShape.large

private const val PREVIEW_TEXT =
    "Le vent se leva sur les remparts, portant avec lui l'odeur âcre de la pluie à venir. " +
        "Elle resserra sa cape et regarda l'horizon, là où les torches de l'armée ennemie " +
        "traçaient une ligne orange dans la nuit."

private const val PREVIEW_CLOSING_TEXT = "Elle savait qu'il ne restait plus beaucoup de temps."

/**
 * The reading preferences turned into display values: colours, typography and spacing. Shared by the reader and its
 * settings, so that the preview shows exactly what reading will look like.
 */
data class ReaderStyle(
    val background: Color,
    val foreground: Color,
    val textStyle: TextStyle,
    val paragraphSpacing: Dp,
    val horizontalPadding: Dp,
    val appearance: NrAppearance = NrAppearance(false, AccentPalette.Default, NrMotion.Full),
)

/** The page and text colours of a reading theme, whatever the theme of the app. */
fun readerColors(theme: ReaderTheme): Pair<Color, Color> = when (theme) {
    ReaderTheme.LIGHT -> LightBackground to LightText
    ReaderTheme.SEPIA -> SepiaBackground to SepiaText
    ReaderTheme.DARK -> DarkBackground to DarkText
    ReaderTheme.OLED -> OledBackground to OledText
}

private val ReaderFont.fontFamily: FontFamily
    get() = when (this) {
        ReaderFont.SANS -> FontFamily.SansSerif
        ReaderFont.SERIF -> FontFamily.Serif
        ReaderFont.MONO -> FontFamily.Monospace
    }

/**
 * The gap between paragraphs is a multiple of the text size, so it is computed from sp rather than dp: it then
 * follows the font scale set in Android, where dp would drift apart from the text for readers who enlarge it.
 */
@Composable
fun rememberReaderStyle(prefs: ReaderPreferences, appearance: NrAppearance = materialAppearance()): ReaderStyle {
    val (background, foreground) = readerColors(prefs.theme)
    val paragraphSpacing = with(LocalDensity.current) {
        (prefs.fontSize * prefs.paragraphGap).sp.toDp()
    }

    return ReaderStyle(
        appearance = appearance,
        background = background,
        foreground = foreground,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontSize = prefs.fontSize.sp,
            lineHeight = (prefs.fontSize * prefs.lineHeight).sp,
            fontFamily = prefs.font.fontFamily,
            textAlign = if (prefs.justify) TextAlign.Justify else TextAlign.Start,
            letterSpacing = 0.sp,
        ),
        paragraphSpacing = paragraphSpacing,
        horizontalPadding = prefs.margin.dp,
    )
}

/** The text as the reader will render it, margin included, the one setting that cannot be judged unseen. */
@Composable
fun ReaderPreview(prefs: ReaderPreferences, modifier: Modifier = Modifier) {
    val style = rememberReaderStyle(prefs)

    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = NrSpace.lg).clip(PreviewShape)
        .background(style.background).border(NrLayout.hairline, colors.outlineVariant, PreviewShape)
        .padding(horizontal = style.horizontalPadding, vertical = NrSpace.xl)) {
        CompositionLocalProvider(LocalContentColor provides style.foreground.copy(alpha = 0.55f)) {
            NrText(NrTextRole.Meta, "Chapitre 12")
        }

        Spacer(Modifier.height(NrSpace.sm))

        val type = style.textStyle.copy(color = style.foreground)
        BasicText(PREVIEW_TEXT, style = type)
        Spacer(Modifier.height(style.paragraphSpacing))
        BasicText(PREVIEW_CLOSING_TEXT, style = type)
    }
}
