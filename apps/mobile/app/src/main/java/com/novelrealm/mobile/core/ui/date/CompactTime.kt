package com.novelrealm.mobile.core.ui.date

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val DAYS_PER_WEEK = 7L

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
private val clockTime = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

/**
 * The age of a post as X writes it beside the name: « à l'instant », « 12 min », « 3 h », « 2 j » within a week, then
 * « 5 déc. » this year and « 5 déc. 2025 » before. A clock ahead of the server's reads as « à l'instant ».
 */
fun compactTimeLabel(instant: Instant, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
    val minutes = Duration.between(instant, now).toMinutes()
    val hours = minutes / MINUTES_PER_HOUR
    val days = hours / HOURS_PER_DAY
    val date = instant.atZone(zone)

    return when {
        minutes < 1 -> "à l'instant"
        hours < 1 -> "$minutes min"
        days < 1 -> "$hours h"
        days < DAYS_PER_WEEK -> "$days j"
        date.year == now.atZone(zone).year -> date.format(dayMonth)
        else -> date.format(dayMonthYear)
    }
}

fun compactTimeLabel(iso: String?, clock: Clock = Clock.systemDefaultZone()): String =
    parseInstant(iso)?.let { compactTimeLabel(it, clock.instant(), clock.zone) }.orEmpty()

/** The moment of a post in full, under the post its page is about: « 14:32 · 5 déc. 2026 ». */
fun fullTimeLabel(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
    val date = instant.atZone(zone)

    return date.format(clockTime) + " · " + date.format(dayMonthYear)
}

fun fullTimeLabel(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
    parseInstant(iso)?.let { fullTimeLabel(it, zone) }.orEmpty()
