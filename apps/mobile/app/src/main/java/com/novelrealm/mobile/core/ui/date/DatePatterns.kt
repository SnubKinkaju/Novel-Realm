package com.novelrealm.mobile.core.ui.date

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class DatePatterns(val locale: Locale, val time: DateTimeFormatter, val day: DateTimeFormatter,
    val year: DateTimeFormatter) {
    val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", locale)
    val shortWeekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", locale)
}

@Composable
internal fun rememberDatePatterns(): DatePatterns {
    val locale = LocalConfiguration.current.locales[0]
    val use24Hours = DateFormat.is24HourFormat(LocalContext.current)

    return remember(locale, use24Hours) {
        fun pattern(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale,
            skeleton), locale)

        DatePatterns(locale, pattern(if (use24Hours) "Hm" else "hm"), pattern("MMMd"), pattern("yMMMd"))
    }
}

internal fun defaultPatterns(locale: Locale): DatePatterns {
    val date = DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale)
    val time = DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(locale)

    return DatePatterns(locale, time, date, date)
}
