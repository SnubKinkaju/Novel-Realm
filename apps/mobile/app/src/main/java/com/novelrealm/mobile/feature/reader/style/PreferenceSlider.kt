package com.novelrealm.mobile.feature.reader.style

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.slider.NrSlider
import com.novelrealm.mobile.core.designsystem.slider.NrSliderSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.preference.reader.ReaderSettings

@Composable
internal fun PreferenceSlider(
    setting: SliderSetting,
    prefs: ReaderSettings,
    onUpdate: ReaderSettingsUpdate,
) {
    val slider = setting.slider
    Column(Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            NrText(NrTextRole.Secondary, setting.label, Modifier.weight(1f))
            NrText(NrTextRole.Label, setting.valueLabel)
        }

        NrSlider(NrSliderSpec(setting.label, setting.valueLabel, slider.read(prefs).coerceIn(slider.range),
            slider.range, slider.steps), { value -> onUpdate { slider.write(it, value) } })
    }
}
