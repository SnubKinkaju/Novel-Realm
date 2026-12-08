package com.novelrealm.mobile.core.ui.date

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val EARLIER_LABEL = "Plus tôt"
private const val TODAY_LABEL = "Aujourd'hui"
private const val YESTERDAY_LABEL = "Hier"
private const val JUST_NOW_LABEL = "à l'instant"

private const val MINUTES_PER_HOUR = 60L
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private const val MINUTES_PER_WEEK = 7 * MINUTES_PER_DAY

internal val longDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
private val monthFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

internal fun parseInstant(iso: String?): Instant? {
    if (iso.isNullOrBlank()) return null

    return runCatching { Instant.parse(iso) }
        .getOrElse { runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull() }
}

fun relativeDayLabel(iso: String?, clock: Clock = Clock.systemDefaultZone()): String =
    relativeDayLabel(iso, LocalDay.from(clock))

internal fun relativeDayLabel(iso: String?, day: LocalDay): String {
    val instant = parseInstant(iso) ?: return EARLIER_LABEL

    val date = instant.atZone(day.zone).toLocalDate()
    val today = day.date

    return when (date) {
        today -> TODAY_LABEL
        today.minusDays(1) -> YESTERDAY_LABEL
        else -> date.format(day.formatter)
    }
}

internal fun compactDateLabel(iso: String?, day: LocalDay): String {
    val local = parseInstant(iso)?.atZone(day.zone) ?: return ""

    return local.format(if (local.toLocalDate() == day.date) timeFormatter else monthFormatter)
}

fun timeLabel(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
    parseInstant(iso)?.atZone(zone)?.toLocalTime()?.format(timeFormatter).orEmpty()

internal fun calendarDay(iso: String?, zone: ZoneId) = parseInstant(iso)?.atZone(zone)?.toLocalDate()

fun dateLabel(iso: String?, zone: ZoneId = ZoneId.systemDefault(),
    formatter: DateTimeFormatter = longDateFormatter): String =
    calendarDay(iso, zone)?.format(formatter).orEmpty()

/**
 * A local clock ahead of the server's gives a negative age: it reads as "just now" rather than "-3 min ago".
 */
fun relativeTimeLabel(iso: String?, clock: Clock = Clock.systemDefaultZone(),
    formatter: DateTimeFormatter = longDateFormatter): String {
    val instant = parseInstant(iso) ?: return ""

    val minutes = Duration.between(instant, clock.instant()).toMinutes()

    return when {
        minutes < 1 -> JUST_NOW_LABEL
        minutes < MINUTES_PER_HOUR -> "il y a $minutes min"
        minutes < MINUTES_PER_DAY -> "il y a ${minutes / MINUTES_PER_HOUR} h"
        minutes < MINUTES_PER_WEEK -> "il y a ${minutes / MINUTES_PER_DAY} j"
        else -> dateLabel(iso, clock.zone, formatter)
    }
}
