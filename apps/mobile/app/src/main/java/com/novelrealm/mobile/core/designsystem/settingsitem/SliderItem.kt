// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.settingsitem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.novelrealm.mobile.core.designsystem.badge.Pill
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import kotlin.math.roundToInt

@Composable
fun SliderItem(
    value: Int,
    valueRange: IntProgression,
    label: String,
    onChange: (Int) -> Unit,
) {
    SliderItem(SliderSetting(label, valueRange), value, onChange)
}

@Composable
fun SliderItem(setting: SliderSetting, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    BaseSliderItem(setting, value, onChange, modifier.fillMaxWidth().padding(SettingsItemDefaults.padding))
}

/** The slider with no padding of its own, which the settings screens give as Mihon's do. */
@Composable
fun BaseSliderItem(setting: SliderSetting, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberNrHaptics()
    val range = setting.values
    val intervals = if (range.isEmpty()) 0 else (range.last - range.first) / range.step
    val steps = (setting.steps ?: (intervals - 1)).coerceAtLeast(0)
    val track = 0f..intervals.coerceAtLeast(1).toFloat()
    // The value stays the caller's: the slider reports a drag through onValueChange and shows what comes back.
    val state = remember(steps, track) { SliderState(steps = steps, trackRange = track) }
    state.value = ((value - range.first) / range.step).coerceIn(0, intervals).toFloat()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
            Column(Modifier.weight(1f)) {
                Text(setting.title, style = setting.labelStyle ?: MaterialTheme.typography.bodyMedium)
                setting.subtitle?.let {
                    Text(it, Modifier.alpha(ContentAlpha.SECONDARY), style = MaterialTheme.typography.bodySmall)
                }
            }

            Pill(setting.valueText ?: value.toString(),
                color = setting.pillColor ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                style = MaterialTheme.typography.bodyMedium)
        }

        Slider(state,
            onValueChange = { position ->
                val next = range.first + position.roundToInt() * range.step

                if (next != value) {
                    onChange(next)
                    haptics.tick()
                }
            }, enabled = intervals > 0)
    }
}
