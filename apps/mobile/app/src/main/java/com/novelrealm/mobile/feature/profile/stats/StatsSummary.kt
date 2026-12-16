package com.novelrealm.mobile.feature.profile.stats

import androidx.annotation.StringRes
import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsDayResponse
import com.novelrealm.mobile.core.designsystem.chart.NrBar
import com.novelrealm.mobile.core.designsystem.chart.NrHeatmapData
import com.novelrealm.mobile.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

private const val HOURS_IN_DAY = 24
private const val MORNING_START = 5
private const val AFTERNOON_START = 12
private const val EVENING_START = 18
private const val NIGHT_START = 23
private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L

/** The four parts of a day a reader reads in, by the hour they start at. */
internal enum class ReadingMoment(@StringRes val verdict: Int, val hours: IntRange) {
    Morning(R.string.profile_stats_morning, MORNING_START until AFTERNOON_START),
    Afternoon(R.string.profile_stats_afternoon, AFTERNOON_START until EVENING_START),
    Evening(R.string.profile_stats_evening, EVENING_START until NIGHT_START),
    /** Past midnight, up to the morning of the next day. */
    Night(R.string.profile_stats_night, NIGHT_START until MORNING_START + HOURS_IN_DAY),
}

/** The part of the day with the most chapters read, or null when no hour has any. */
internal fun readingMoment(hours: List<Long>): ReadingMoment? {
    if (hours.sum() == 0L) return null

    return ReadingMoment.entries.maxBy { moment -> moment.hours.sumOf { hours.getOrElse(it % HOURS_IN_DAY) { 0 } } }
}

/** One bar per month, named by its short localized name. */
internal fun monthBars(stats: MemberStatsResponse, locale: java.util.Locale): List<NrBar> = stats.months.map { month ->
    val date = YearMonth.parse(month.month)
    val short = date.month.getDisplayName(TextStyle.SHORT, locale)
    val full = date.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    NrBar(short.take(1).uppercase(locale), month.chapters, "${full}|${date.year}|${month.chapters}")
}

/** One bar per hour of the day; the stats section adds localized display labels. */
internal fun hourBars(hours: List<Long>): List<NrBar> = hours.mapIndexed { hour, count ->
    NrBar("", count, "$hour|$count")
}

/** The calendar of the last days, its first one put on its weekday, Monday first. */
internal fun calendar(days: List<StatsDayResponse>): NrHeatmapData {
    val first = days.firstOrNull()?.let { LocalDate.parse(it.date) } ?: return NrHeatmapData(emptyList(), 0)

    return NrHeatmapData(days.map { it.chapters }, first.dayOfWeek.value - 1)
}

/** The time spent reading, in whole hours and the minutes past them. */
internal fun readingTime(milliseconds: Long): Pair<Long, Long> {
    val minutes = milliseconds / MILLIS_PER_MINUTE

    return minutes / MINUTES_PER_HOUR to minutes % MINUTES_PER_HOUR
}

/** What the chart of months tells, for a screen reader. */
internal fun bestMonth(stats: MemberStatsResponse, locale: java.util.Locale): Pair<String, Long>? =
    stats.months.maxByOrNull { it.chapters }?.takeIf { it.chapters > 0 }?.let { month ->
        YearMonth.parse(month.month).month.getDisplayName(TextStyle.FULL_STANDALONE, locale) to month.chapters
    }
