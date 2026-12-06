package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.feature.reader.style.ReaderSlider
import com.novelrealm.mobile.feature.reader.style.SliderSetting
import com.novelrealm.mobile.feature.reader.style.oneDecimal

internal fun readerLayoutSliders(prefs: ReaderPreferences) = listOf(
    SliderSetting("Interligne", oneDecimal(prefs.lineHeight), ReaderSlider.LINE_HEIGHT),
    SliderSetting("Espace entre les paragraphes", "${oneDecimal(prefs.paragraphGap)} em",
        ReaderSlider.PARAGRAPH_GAP),
    SliderSetting("Marges latérales", "${prefs.margin} dp", ReaderSlider.MARGIN),
)
