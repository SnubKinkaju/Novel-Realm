package com.novelrealm.mobile.core.designsystem.gesture

internal data class NrPressActions(val clickLabel: String, val onClick: () -> Unit,
    val holdLabel: String, val onHold: (() -> Unit)?)
