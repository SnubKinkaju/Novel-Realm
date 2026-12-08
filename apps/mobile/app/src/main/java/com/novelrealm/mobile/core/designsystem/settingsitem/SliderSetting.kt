// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.settingsitem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

data class SliderSetting(val title: String, val values: IntProgression, val valueText: String? = null,
    val subtitle: String? = null, val steps: Int? = null, val labelStyle: TextStyle? = null,
    val pillColor: Color? = null)
