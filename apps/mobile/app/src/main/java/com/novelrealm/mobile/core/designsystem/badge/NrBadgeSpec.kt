package com.novelrealm.mobile.core.designsystem.badge

sealed interface NrBadgeSpec {
    data class Count(val value: Long, val cap: Long = 99, val showZero: Boolean = false,
        val description: String = value.toString()) : NrBadgeSpec
    data class Status(val label: String) : NrBadgeSpec
    data class Dot(val description: String = "Non lu", val muted: Boolean = false) : NrBadgeSpec
}

internal fun NrBadgeSpec.Count.display(): String? = when {
    value < 0 || value == 0L && !showZero -> null
    value > cap -> "$cap+"
    else -> value.toString()
}
