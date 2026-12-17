package com.novelrealm.mobile.core.designsystem.slider

internal data class NrSliderSpec(
    val label: String,
    val valueLabel: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
    val steps: Int = 0,
    val enabled: Boolean = true,
)
