package com.novelrealm.mobile.core.ui.date

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val DAYS_PER_WEEK = 7L

/**
 * A post shows its age in minutes, hours or days during the first week, then its date. Future posts show “just now”.
 */
internal fun compactTimeLabel(instant: Instant, now: Instant, zone: ZoneId, patterns: DatePatterns): UiText {
    val minutes = Duration.between(instant, now).toMinutes()
    val hours = minutes / MINUTES_PER_HOUR
    val days = hours / HOURS_PER_DAY
    val date = instant.atZone(zone)

    return when {
        minutes < 1 -> UiText.Resource(R.string.ui_date_just_now_label)
        hours < 1 -> UiText.Plural(R.plurals.ui_date_compact_minute_count, minutes.toInt())
        days < 1 -> UiText.Plural(R.plurals.ui_date_compact_hour_count, hours.toInt())
        days < DAYS_PER_WEEK -> UiText.Plural(R.plurals.ui_date_compact_day_count, days.toInt())
        date.year == now.atZone(zone).year -> UiText.Raw(date.format(patterns.day))
        else -> UiText.Raw(date.format(patterns.year))
    }
}

internal fun compactTimeLabel(iso: String?, patterns: DatePatterns, clock: Clock = Clock.systemDefaultZone()): UiText =
    parseInstant(iso)?.let { compactTimeLabel(it, clock.instant(), clock.zone, patterns) } ?: UiText.Raw("")

internal fun fullTimeLabel(iso: String?, patterns: DatePatterns, zone: ZoneId = ZoneId.systemDefault()): UiText {
    val date = parseInstant(iso)?.atZone(zone) ?: return UiText.Raw("")

    return UiText.Resource(R.string.ui_date_full_time_label,
        listOf(date.format(patterns.time), date.format(patterns.year)))
}
