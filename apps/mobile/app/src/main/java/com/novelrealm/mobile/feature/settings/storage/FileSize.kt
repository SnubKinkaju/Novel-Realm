package com.novelrealm.mobile.feature.settings.storage

import java.util.Locale

private const val STEP = 1000.0
private const val ONE_DECIMAL_BELOW = 10.0
private val UNITS = listOf("o", "Ko", "Mo", "Go", "To")

/**
 * A size in the French units, « 683 Mo » or « 2,1 Go », whatever the language of the phone: Android's formatter would
 * write « MB » on a phone set in English, in an app that speaks French everywhere else.
 */
internal fun fileSize(bytes: Long): String {
    var value = bytes.coerceAtLeast(0L).toDouble()
    var unit = 0

    while (value >= STEP && unit < UNITS.lastIndex) {
        value /= STEP
        unit++
    }

    val decimals = if (unit > 0 && value < ONE_DECIMAL_BELOW) 1 else 0
    val number = String.format(Locale.FRENCH, "%.${decimals}f", value).removeSuffix(",0")

    return "$number ${UNITS[unit]}"
}
