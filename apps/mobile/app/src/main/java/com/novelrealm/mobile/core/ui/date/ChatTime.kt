package com.novelrealm.mobile.core.ui.date

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.time.LocalDate
import java.time.ZonedDateTime

private const val RECENT_DAYS = 6L

private enum class ChatDistance { Today, Yesterday, Week, Year, Older }

private fun distance(date: LocalDate, today: LocalDate): ChatDistance = when {
    date == today -> ChatDistance.Today
    date == today.minusDays(1) -> ChatDistance.Yesterday
    date > today.minusDays(RECENT_DAYS + 1) && date < today -> ChatDistance.Week
    date.year == today.year -> ChatDistance.Year
    else -> ChatDistance.Older
}

private fun local(iso: String?, day: LocalDay): ZonedDateTime? = parseInstant(iso)?.atZone(day.zone)

internal fun chatDividerLabel(iso: String?, day: LocalDay): UiText {
    val at = local(iso, day) ?: return UiText.Raw("")
    val time = at.format(day.patterns.time)

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> UiText.Resource(R.string.ui_chat_today_label, listOf(time))
        ChatDistance.Yesterday -> UiText.Resource(R.string.ui_chat_yesterday_label, listOf(time))
        ChatDistance.Week -> UiText.Resource(R.string.ui_chat_date_time_label,
            listOf(at.format(day.patterns.weekday), time))
        ChatDistance.Year -> UiText.Resource(R.string.ui_chat_date_time_label,
            listOf(at.format(day.patterns.day), time))
        ChatDistance.Older -> UiText.Resource(R.string.ui_chat_date_time_label,
            listOf(at.format(day.patterns.year), time))
    }
}

internal fun chatListTime(iso: String?, day: LocalDay): UiText {
    val at = local(iso, day) ?: return UiText.Raw("")

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> UiText.Raw(at.format(day.patterns.time))
        ChatDistance.Yesterday -> UiText.Resource(R.string.ui_date_yesterday_label)
        ChatDistance.Week -> UiText.Raw(at.format(day.patterns.shortWeekday))
        ChatDistance.Year -> UiText.Raw(at.format(day.patterns.day))
        ChatDistance.Older -> UiText.Raw(at.format(day.patterns.year))
    }
}

internal fun chatSentLabel(iso: String?, day: LocalDay): UiText {
    val at = local(iso, day) ?: return UiText.Resource(R.string.ui_chat_sending_state)
    val time = at.format(day.patterns.time)

    return when (distance(at.toLocalDate(), day.date)) {
        ChatDistance.Today -> UiText.Resource(R.string.ui_chat_sent_today_label, listOf(time))
        ChatDistance.Yesterday -> UiText.Resource(R.string.ui_chat_sent_yesterday_label, listOf(time))
        ChatDistance.Week, ChatDistance.Year -> UiText.Resource(R.string.ui_chat_sent_date_label,
            listOf(at.format(day.patterns.day), time))
        ChatDistance.Older -> UiText.Resource(R.string.ui_chat_sent_date_label,
            listOf(at.format(day.patterns.year), time))
    }
}

internal fun chatClock(iso: String?, day: LocalDay): String = local(iso, day)?.format(day.patterns.time).orEmpty()
