package com.novelrealm.mobile.feature.reader.style

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.selection.selectionStyle

private val ToggleChipShape = RoundedCornerShape(13.dp)

private const val SWATCH_SAMPLE = "Aa"
private const val SELECTED_DESCRIPTION = "Sélectionné"

data class SliderSetting(
    val label: String,
    val valueLabel: String,
    val slider: ReaderSlider,
)

/** A labelled slider; the [compact] one fits the reader's sheet, the other one the settings screen. */
@Composable
internal fun PreferenceSlider(
    setting: SliderSetting,
    prefs: ReaderPreferences,
    onUpdate: ReaderPreferencesUpdate,
    compact: Boolean,
) {
    val slider = setting.slider
    val padding = if (compact) Modifier.padding(horizontal = 20.dp) else Modifier.padding(16.dp, 10.dp)
    val labelStyle = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge

    Column(modifier = padding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = setting.label,
                style = labelStyle,
                fontWeight = FontWeight.Medium.takeUnless { compact },
                modifier = Modifier.weight(1f),
            )

            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                Text(
                    text = setting.valueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 4.dp),
                )
            }
        }

        Slider(
            value = slider.read(prefs).coerceIn(slider.range),
            onValueChange = { value -> onUpdate { slider.write(it, value) } },
            valueRange = slider.range,
            steps = slider.steps,
        )
    }
}

/** The swatches of the settings screen, and the more compact ones of the reader's sheet. */
internal enum class SwatchSize(val height: Dp, val shape: RoundedCornerShape, val markSize: Dp, val labelGap: Dp) {
    SCREEN(height = 56.dp, shape = RoundedCornerShape(14.dp), markSize = 20.dp, labelGap = 6.dp),
    SHEET(height = 46.dp, shape = RoundedCornerShape(13.dp), markSize = 18.dp, labelGap = 5.dp),
}

/** The reading themes as swatches painted with their real page and text colours. */
@Composable
internal fun ThemeSwatches(
    selected: ReaderTheme,
    size: SwatchSize,
    onSelect: (ReaderTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        ReaderTheme.entries.forEach { theme ->
            ThemeSwatch(theme = theme, selected = theme == selected, size = size, onClick = { onSelect(theme) })
        }
    }
}

@Composable
private fun RowScope.ThemeSwatch(
    theme: ReaderTheme,
    selected: Boolean,
    size: SwatchSize,
    onClick: () -> Unit,
) {
    val (background, foreground) = readerColors(theme)
    val accent = if (selected) MaterialTheme.colorScheme.primary else null

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(size.height)
                .clip(size.shape)
                .background(background)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = accent ?: MaterialTheme.colorScheme.outlineVariant,
                    shape = size.shape,
                )
                .clickable(onClick = onClick),
        ) {
            SwatchCenter(selected = selected, size = size, foreground = foreground)
        }

        Spacer(Modifier.height(size.labelGap))
        Text(
            text = theme.label,
            style = MaterialTheme.typography.labelSmall,
            color = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SwatchCenter(selected: Boolean, size: SwatchSize, foreground: Color) {
    if (selected) {
        SelectedMark(size = size.markSize)

        return
    }

    val typography = MaterialTheme.typography

    Text(
        text = SWATCH_SAMPLE,
        style = if (size == SwatchSize.SCREEN) typography.titleMedium else typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = foreground,
    )
}

data class ToggleOption(
    val icon: ImageVector,
    val label: String,
    val active: Boolean,
)

/** A compact toggle button, easier to read in a sheet than switches stacked on top of each other. */
@Composable
internal fun ToggleChip(
    option: ToggleOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = selectionStyle(option.active)

    Surface(
        color = style.container,
        shape = ToggleChipShape,
        modifier = modifier.border(1.dp, style.border, ToggleChipShape),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp, horizontal = 4.dp),
        ) {
            Icon(option.icon, contentDescription = null, tint = style.content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(5.dp))
            Text(
                text = option.label,
                style = MaterialTheme.typography.labelSmall,
                color = style.content,
                fontWeight = if (option.active) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SelectedMark(size: Dp) {
    Icon(
        Icons.Filled.Check,
        contentDescription = SELECTED_DESCRIPTION,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(size),
    )
}
