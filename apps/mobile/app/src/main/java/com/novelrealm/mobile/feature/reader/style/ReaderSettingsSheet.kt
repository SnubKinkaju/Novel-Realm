package com.novelrealm.mobile.feature.reader.style

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.data.preferences.ReaderFont
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.designsystem.settings.SegmentedChoice
import com.novelrealm.mobile.core.designsystem.settings.SegmentedChoices

private val SheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

/** Capped, so that on a small screen the sheet never covers the whole text: settings are judged on the page. */
private val SheetMaxHeight = 460.dp

private val SheetPadding = 20.dp

/**
 * Written by hand rather than with `ModalBottomSheet`, whose experimental Material 3 signature changes from one
 * version to the next: the gap between the Compose BOM and the `lifecycle` and `activity` libraries already caused a
 * `NoSuchMethodError` of that kind.
 */
@Composable
fun ReaderSettingsSheet(
    prefs: ReaderPreferences,
    onUpdate: ReaderPreferencesUpdate,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = SheetShape,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .heightIn(max = SheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(bottom = SheetPadding),
        ) {
            SheetHeader(isDefault = prefs == ReaderPreferences.DEFAULT, onReset = onReset)
            AmbianceChoice(prefs = prefs, onUpdate = onUpdate)
            FontChoice(prefs = prefs, onUpdate = onUpdate)
            LayoutSliders(prefs = prefs, onUpdate = onUpdate)
            ComfortToggles(prefs = prefs, onUpdate = onUpdate)
            DiscussionToggles(prefs = prefs, onUpdate = onUpdate)
        }
    }
}

@Composable
private fun ColumnScope.SheetHeader(isDefault: Boolean, onReset: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = 10.dp)
            .align(Alignment.CenterHorizontally)
            .size(width = 38.dp, height = 4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SheetPadding, end = 8.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Text(
            text = "Réglages de lecture",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )

        TextButton(onClick = onReset, enabled = !isDefault) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Défaut", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ColumnScope.AmbianceChoice(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SheetLabel("Ambiance")
    ThemeSwatches(
        selected = prefs.theme,
        size = SwatchSize.SHEET,
        onSelect = { theme -> onUpdate { it.copy(theme = theme) } },
        modifier = Modifier.padding(horizontal = SheetPadding),
    )
}

@Composable
private fun ColumnScope.FontChoice(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SheetLabel("Police")
    Box(modifier = Modifier.padding(horizontal = SheetPadding)) {
        SegmentedChoice(
            choices = SegmentedChoices(ReaderFont.entries.toList(), prefs.font) { it.label },
            onSelect = { font -> onUpdate { it.copy(font = font) } },
        )
    }
}

@Composable
private fun ColumnScope.LayoutSliders(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    val margin = if (prefs.margin == 0) "Aucune" else "${prefs.margin}"

    val slider: @Composable (SliderSetting) -> Unit = { setting ->
        PreferenceSlider(setting = setting, prefs = prefs, onUpdate = onUpdate, compact = true)
    }

    SheetLabel("Mise en page")
    slider(SliderSetting("Taille", "${prefs.fontSize}", ReaderSlider.FONT_SIZE))
    slider(SliderSetting("Interligne", oneDecimal(prefs.lineHeight), ReaderSlider.LINE_HEIGHT))
    slider(SliderSetting("Paragraphes", oneDecimal(prefs.paragraphGap), ReaderSlider.PARAGRAPH_GAP))
    slider(SliderSetting("Marges", margin, ReaderSlider.MARGIN))
}

@Composable
private fun ColumnScope.ComfortToggles(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SheetLabel("Confort")
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetPadding),
    ) {
        ToggleChip(
            option = ToggleOption(Icons.Filled.FormatAlignJustify, "Justifié", prefs.justify),
            onClick = { onUpdate { it.copy(justify = !it.justify) } },
            modifier = Modifier.weight(1f),
        )

        ToggleChip(
            option = ToggleOption(Icons.Filled.Visibility, "Écran allumé", prefs.keepScreenOn),
            onClick = { onUpdate { it.copy(keepScreenOn = !it.keepScreenOn) } },
            modifier = Modifier.weight(1f),
        )

        ToggleChip(
            option = ToggleOption(Icons.Filled.Fullscreen, "Plein écran", prefs.fullscreen),
            onClick = { onUpdate { it.copy(fullscreen = !it.fullscreen) } },
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Doubled here while the setting also lives in Profile › Reading: it is while reading that the marks turn out to be
 * in the way, and having to leave the chapter to switch them off guarantees nobody does.
 */
@Composable
private fun ColumnScope.DiscussionToggles(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SheetLabel("Discussions")
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetPadding),
    ) {
        ToggleChip(
            option = ToggleOption(
                icon = Icons.AutoMirrored.Filled.Comment,
                label = "Commentaires dans le texte",
                active = prefs.inTextComments,
            ),
            onClick = { onUpdate { it.copy(inTextComments = !it.inTextComments) } },
            modifier = Modifier.weight(1f),
        )

        ToggleChip(
            option = ToggleOption(
                icon = Icons.Outlined.EmojiEmotions,
                label = "Réactions sous les paragraphes",
                active = prefs.inTextReactions,
            ),
            onClick = { onUpdate { it.copy(inTextReactions = !it.inTextReactions) } },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = SheetPadding, end = SheetPadding, top = 18.dp, bottom = 10.dp),
    )
}
