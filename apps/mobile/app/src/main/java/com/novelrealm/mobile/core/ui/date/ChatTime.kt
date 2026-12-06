package com.novelrealm.mobile.core.ui.date

import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val RECENT_DAYS = 6L

private val chatTime = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
private val chatWeekday = DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE)
private val chatShortWeekday = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)
private val chatDay = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
private val chatDayOfYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)

private enum class ChatDistance { Today, Yesterday, Week, Year, Older }

private fun distance(date: LocalDate, today: LocalDate): ChatDistance = when {
    date == today -> ChatDistance.Today
    date == today.minusDays(1) -> ChatDistance.Yesterday
    date > today.minusDays(RECENT_DAYS + 1) && date < today -> ChatDistance.Week
    date.year == today.year -> ChatDistance.Year
    else -> ChatDistance.Older
}

private fun local(iso: String?, day: LocalDay): ZonedDateTime? = parseInstant(iso)?.atZone(day.zone)

/**
 * The divider between two moments of a conversation, always in French whatever the numeric date setting:
 * « Aujourd'hui 14:32 », « Hier 09:10 », « mardi 18:05 », « 3 déc. 18:05 », « 3 déc. 2025 18:05 ».
 */
internal fun chatDividerLabel(iso: String?, day: LocalDay): String {
    val at = local(iso, day) ?: return ""
    val time = at.format(chatTime)

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> "Aujourd'hui $time"
        ChatDistance.Yesterday -> "Hier $time"
        ChatDistance.Week -> "${at.format(chatWeekday)} $time"
        ChatDistance.Year -> "${at.format(chatDay)} $time"
        ChatDistance.Older -> "${at.format(chatDayOfYear)} $time"
    }
}

/**
 * The time of a conversation's last message in the list: « 14:32 », « Hier », « mar. », « 3 déc. », « 3 déc. 2025 ».
 */
internal fun chatListTime(iso: String?, day: LocalDay): String {
    val at = local(iso, day) ?: return ""

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> at.format(chatTime)
        ChatDistance.Yesterday -> "Hier"
        ChatDistance.Week -> at.format(chatShortWeekday)
        ChatDistance.Year -> at.format(chatDay)
        ChatDistance.Older -> at.format(chatDayOfYear)
    }
}

/**
 * When a message was sent, as its menu says it: « Envoyé à 14:32 », « Envoyé hier à 09:10 »,
 * « Envoyé le 3 déc. à 18:05 ».
 */
internal fun chatSentLabel(iso: String?, day: LocalDay): String {
    val at = local(iso, day) ?: return "Envoi…"
    val time = at.format(chatTime)

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> "Envoyé à $time"
        ChatDistance.Yesterday -> "Envoyé hier à $time"
        ChatDistance.Week, ChatDistance.Year -> "Envoyé le ${at.format(chatDay)} à $time"
        ChatDistance.Older -> "Envoyé le ${at.format(chatDayOfYear)} à $time"
    }
}

/** The bare time of a message, « 14:32 », shown under it on a tap. */
internal fun chatClock(iso: String?, day: LocalDay): String = local(iso, day)?.format(chatTime).orEmpty()
