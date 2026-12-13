package com.novelrealm.mobile.feature.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.Locale
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.feature.reader.style.ReaderSlider
import com.novelrealm.mobile.feature.reader.style.SliderSetting
import com.novelrealm.mobile.feature.reader.style.oneDecimal

@Composable
internal fun readerLayoutSliders(prefs: ReaderPreferences, locale: Locale) = listOf(
    SliderSetting(stringResource(R.string.reader_settings_line_spacing_label), oneDecimal(prefs.lineHeight, locale),
        ReaderSlider.LINE_HEIGHT),
    SliderSetting(stringResource(R.string.reader_settings_paragraph_spacing_label),
        stringResource(R.string.reader_settings_paragraph_spacing_value, oneDecimal(prefs.paragraphGap, locale)),
        ReaderSlider.PARAGRAPH_GAP),
    SliderSetting(stringResource(R.string.reader_settings_margins_label),
        stringResource(R.string.reader_settings_margins_value, prefs.margin), ReaderSlider.MARGIN),
)
