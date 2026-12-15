// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: parseChapterDate, parseMonthDay and
// placeDatesInYears.
// Modified for Novel Realm: the words, the pattern, its locale and its zone read from the theme and site files rather
// than constants of the class, the months read whatever their case, a clock passed in, and the dates placed in years
// on an immutable list.
package com.novelrealm.mobile.core.data.source.theme

import com.novelrealm.mobile.core.data.source.novel.SChapter
import java.time.Clock
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.serialization.Serializable

private val NUMBER = Regex("""\d+""")
private val MONTH_DAY = Regex("""(\d{2})/(\d{2})""")

/**
 * How a site writes the date of a chapter: [pattern], a pattern of java.time in the language of [locale], tried with
 * the [fallback] patterns after it, in [zone]; [relative] when the site may also write `3 days ago`, and
 * [withoutYear] when it writes `MM/dd` alone.
 */
@Serializable
data class ChapterDateFormat(
    val pattern: String = "MMMM d, yyyy",
    val locale: String = "en",
    val zone: String = "UTC",
    val fallback: List<String> = emptyList(),
    val relative: Boolean = true,
    val withoutYear: Boolean = false,
)

/** Reads the dates of the chapters of a site, as [format] and the relative [words] of its theme say, at [clock]. */
class ChapterDateReader(
    private val format: ChapterDateFormat,
    private val words: RelativeDateWords,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val zone: ZoneId = ZoneId.of(format.zone)
    private val formatters = (listOf(format.pattern) + format.fallback).map { pattern ->
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern(pattern)
            .toFormatter(Locale.forLanguageTag(format.locale))
    }

    // A word must not follow a letter, otherwise "ay" matches inside "mayıs", "may" and "days".
    private val units: List<Pair<Regex, ChronoUnit>> = listOf(
        words.year to ChronoUnit.YEARS,
        words.month to ChronoUnit.MONTHS,
        words.week to ChronoUnit.WEEKS,
        words.day to ChronoUnit.DAYS,
        words.hour to ChronoUnit.HOURS,
        words.minute to ChronoUnit.MINUTES,
        words.second to ChronoUnit.SECONDS,
    ).filter { (unitWords, _) -> unitWords.isNotEmpty() }.map { (unitWords, unit) ->
        Regex("""(?<!\p{L})(?:${unitWords.joinToString("|") { Regex.escape(it) }})""") to unit
    }

    /** The date [text] as epoch milliseconds, or 0 when it is missing or unreadable. */
    fun read(text: String?): Long {
        val value = text?.let(::withoutDuals) ?: return 0

        return monthDay(value) ?: relative(value.lowercase(Locale.ROOT)) ?: absolute(value)
    }

    /**
     * [chapters], newest first, with the dates read without a year placed in theirs: an older chapter whose day
     * falls after that of the newer one is from an earlier year.
     */
    fun placeInYears(chapters: List<SChapter>): List<SChapter> {
        if (!format.withoutYear) return chapters

        var newer: LocalDate? = null

        return chapters.map { chapter ->
            if (chapter.dateUpload == 0L) return@map chapter

            var date = Instant.ofEpochMilli(chapter.dateUpload).atZone(zone).toLocalDate()

            while (newer != null && date > newer) date = date.minusYears(1)

            newer = date
            chapter.copy(dateUpload = startOf(date))
        }
    }

    private fun withoutDuals(text: String): String =
        words.duals.entries.fold(text) { value, (dual, replacement) -> value.replace(dual, replacement) }

    // A month and a day no calendar holds, such as `25/12` from a site that writes the day first, reads as no date.
    private fun monthDay(text: String): Long? {
        val match = MONTH_DAY.matchEntire(text)?.takeIf { format.withoutYear } ?: return null
        val today = LocalDate.now(clock.withZone(zone))
        val date = try {
            MonthDay.of(match.groupValues[1].toInt(), match.groupValues[2].toInt()).atYear(today.year)
        } catch (_: DateTimeException) {
            null
        }

        return date?.let { startOf(if (it.isAfter(today)) it.minusYears(1) else it) }
    }

    private fun relative(normalized: String): Long? {
        val today = LocalDate.now(clock.withZone(zone))

        return when {
            !format.relative -> null
            words.today.any(normalized::startsWith) -> startOf(today)
            words.yesterday.any(normalized::startsWith) -> startOf(today.minusDays(1))
            else -> ago(normalized)
        }
    }

    private fun ago(normalized: String): Long? {
        val amount = NUMBER.find(normalized)?.value?.toLongOrNull()
        val unit = units.firstOrNull { (regex, _) -> regex.containsMatchIn(normalized) }?.second

        return if (amount != null && unit != null) {
            ZonedDateTime.now(clock.withZone(zone)).minus(amount, unit).toInstant().toEpochMilli()
        } else {
            null
        }
    }

    private fun absolute(text: String): Long =
        formatters.asSequence().map { it.tryParseDate(text, zone) }.firstOrNull { it != 0L } ?: 0L

    private fun startOf(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
}
