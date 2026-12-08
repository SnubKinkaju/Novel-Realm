package com.novelrealm.mobile.feature.profile.stats

import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsDayResponse
import com.novelrealm.mobile.core.designsystem.chart.NrBar
import com.novelrealm.mobile.core.designsystem.chart.NrHeatmapData
import com.novelrealm.mobile.core.designsystem.chart.NrShare
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val french = Locale.FRENCH
private const val HOURS_LABELLED_EVERY = 6
private const val HOURS_IN_DAY = 24
private const val MORNING_START = 5
private const val AFTERNOON_START = 12
private const val EVENING_START = 18
private const val NIGHT_START = 23

/** The four parts of a day a reader reads in, by the hour they start at. */
internal enum class ReadingMoment(val verdict: String, val hours: IntRange) {
    Morning("Plutôt le matin", MORNING_START until AFTERNOON_START),
    Afternoon("Plutôt l’après-midi", AFTERNOON_START until EVENING_START),
    Evening("Plutôt le soir", EVENING_START until NIGHT_START),
    /** Past midnight, up to the morning of the next day. */
    Night("Plutôt la nuit", NIGHT_START until MORNING_START + HOURS_IN_DAY),
}

/** The part of the day with the most chapters read, or null when no hour has any. */
internal fun readingMoment(hours: List<Long>): ReadingMoment? {
    if (hours.sum() == 0L) return null

    return ReadingMoment.entries.maxBy { moment -> moment.hours.sumOf { hours.getOrElse(it % HOURS_IN_DAY) { 0 } } }
}

internal fun chapters(count: Long): String = if (count > 1) "$count chapitres" else "$count chapitre"

internal fun days(count: Long): String = if (count > 1) "$count jours" else "$count jour"

/** One bar per month, named by its short French name, such as "janv.". */
internal fun monthBars(stats: MemberStatsResponse): List<NrBar> = stats.months.map { month ->
    val date = YearMonth.parse(month.month)
    val short = date.month.getDisplayName(TextStyle.SHORT, french)
    val full = date.month.getDisplayName(TextStyle.FULL_STANDALONE, french)

    NrBar(short.take(1).uppercase(french), month.chapters, "$full ${date.year} : ${chapters(month.chapters)}")
}

/** One bar per hour of the day, labelled every six hours. */
internal fun hourBars(hours: List<Long>): List<NrBar> = hours.mapIndexed { hour, count ->
    NrBar(if (hour % HOURS_LABELLED_EVERY == 0) "${hour}h" else "", count, "${hour}h : ${chapters(count)}")
}

/** The calendar of the last days, its first one put on its weekday, Monday first. */
internal fun calendar(days: List<StatsDayResponse>): NrHeatmapData {
    val first = days.firstOrNull()?.let { LocalDate.parse(it.date) } ?: return NrHeatmapData(emptyList(), 0)

    return NrHeatmapData(days.map { it.chapters }, first.dayOfWeek.value - 1)
}

internal fun genreShares(stats: MemberStatsResponse): List<NrShare> = stats.genres.map { NrShare(it.name, it.chapters) }

/** What the chart of months tells, for a screen reader. */
internal fun monthsSummary(stats: MemberStatsResponse): String {
    val best = stats.months.maxByOrNull { it.chapters }?.takeIf { it.chapters > 0 } ?: return "Aucune lecture"
    val month = YearMonth.parse(best.month).month.getDisplayName(TextStyle.FULL_STANDALONE, french)

    return "Chapitres lus par mois, le plus en $month : ${chapters(best.chapters)}"
}
