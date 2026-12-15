// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/chapter/service/ChapterRecognition.kt.
// Modified for Novel Realm: the recognition of a single chapter alone, parseChapterNumber and what it calls, the
// number turned into a double without the text of DecimalFormat, which is not thread-safe and costs a formatter a row
// on a list of thousands; the recognition of a whole list, which fills the numbers a name does not tell, is left out.
package com.novelrealm.mobile.core.data.source.novel

import kotlin.math.round

/**
 * Recognizes the chapter number of a chapter from its name, as Mihon does for every source: the volume or season is
 * taken out, a part becomes the letter of a sub-chapter, and the chapter number is the number after "ch." or else the
 * first one left.
 *
 * -R> = regex conversion.
 */
object ChapterRecognition {

    /**
     * A number with optional decimals and a trailing word or letter, e.g. 12, 12.5, 12a, 12.extra
     */
    private const val NUMBER_PATTERN = """([0-9]+)(\.[0-9]+)?(\.?[a-z]+)?"""

    /** The last of the letters of a sub-chapter, i, as the decimals they used to stand for. */
    private const val LAST_LETTER = 'i'

    /** The tenths a letter of a sub-chapter adds, at most .9 for i. */
    private const val TENTHS = 10.0

    /** The precision a number keeps, three decimals. */
    private const val THOUSANDTHS = 1000.0

    private const val MAX_PART = 26

    /** The number some sources give a chapter on purpose to say it has none. */
    private const val NUMBERED_NONE = -2.0

    private const val EXTRA = 0.99
    private const val OMAKE = 0.98
    private const val SPECIAL = 0.97

    /**
     * Example: Mokushiroku Alice Vol.1 Ch. 4: Misrepresentation -R> 4
     */
    private val basic = Regex("""(?<=ch\.) *$NUMBER_PATTERN""")

    /**
     * Example: Bleach 567: Down With Snowwhite -R> 567
     */
    private val number = Regex(NUMBER_PATTERN)

    /**
     * Example: Onepunch-Man Punch Ver002 028 -R> Onepunch-Man Punch 028
     */
    private val unwanted = Regex("""\b(?:ver|version)[^a-z]?[0-9]+""")

    /**
     * Example: One Piece 12 special -R> One Piece 12special
     */
    private val unwantedWhiteSpace = Regex("""\s(?=extra|special|omake)""")

    /**
     * A volume or season, the short forms only right before the number since "s" also ends words.
     * Example: Mokushiroku Alice Vol.1 Ch. 4: Misrepresentation -R> 1, The Gamer S3 - Chapter 20 -R> 3
     */
    private val volume = Regex("""\b(?:(?:vol(?:ume)?|season)[^a-z0-9]? *|[vs]\.?)([0-9]+(?:\.[0-9]+)?)\b""")

    /**
     * Example: Chapter 1.5 Part II -R> b
     */
    private val part = Regex("""\bpart\.? *([0-9]+|i{1,3}|iv|vi{0,3}|ix|x)\b""")

    private val romanNumerals = listOf("i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x")

    /**
     * A recognized number, with the letter of a sub-chapter like the a in 19a. Kept apart from the value so that
     * chapters can still be compared and numbered after each other.
     */
    private data class RecognizedNumber(val value: Double, val letter: Char? = null) {

        /**
         * The number as a double, kept to three decimals as Mihon writes it. A letter only counts without decimals,
         * from .1 for a up to .9 for i, e.g. 19a -R> 19.1 and 1.5a -R> 1.5.
         */
        fun toDouble(): Double {
            val written = round(value * THOUSANDTHS) / THOUSANDTHS
            val tenths = letter?.let { it - 'a' + 1 }

            return if (tenths != null && tenths < TENTHS && written % 1.0 == 0.0) written + tenths / TENTHS else written
        }
    }

    /**
     * Recognizes the chapter number of a single chapter of the novel [novelTitle], keeping [chapterNumber] when the
     * source gave one; -1 when its name has none.
     */
    fun parseChapterNumber(novelTitle: String, chapterName: String, chapterNumber: Double? = null): Double {
        if (chapterNumber != null && chapterNumber.isKnown()) return chapterNumber

        return parseName(cleanName(novelTitle, chapterName))?.toDouble() ?: chapterNumber ?: -1.0
    }

    /**
     * Whether the source gave a number: -1 and below mean it didn't, except -2 which some sources use on purpose.
     */
    private fun Double.isKnown(): Boolean = this == NUMBERED_NONE || this > -1.0

    private fun cleanName(novelTitle: String, chapterName: String): String =
        chapterName.lowercase().replace(novelTitle.lowercase(), "")

    /**
     * Returns the chapter number in [name], a chapter name with the novel title removed, or `null` if it has none. A
     * part after the chapter number becomes its letter, e.g. Chapter 1.5 Part I -R> 1.5a.
     */
    private fun parseName(name: String): RecognizedNumber? {
        // The volume can't also be the chapter number
        val withoutVolume = volume.replace(name, " ")
        val partMatch = part.find(withoutVolume)
        val partLetter = partMatch?.groupValues?.get(1)?.let(::parsePart)?.takeIf { it in 1..MAX_PART }
            ?.let { 'a' + it - 1 }
        val numbered = if (partMatch != null && partLetter != null) {
            parseNumber(withoutVolume.removeRange(partMatch.range))
                // A letter written in the number is what the source numbers the chapter by
                ?.let { number -> if (number.letter == null) number.copy(letter = partLetter) else number }
        } else {
            null
        }

        // Without another number, e.g. "Part 3", the part is the chapter number
        return numbered ?: parseNumber(withoutVolume)
    }

    private fun parsePart(part: String): Int = part.toIntOrNull() ?: (romanNumerals.indexOf(part) + 1)

    /**
     * Returns the number after "ch." or else the first one, leaving out version tags when there are several.
     */
    private fun parseNumber(name: String): RecognizedNumber? {
        val cleanName = name
            .trim()
            // Some sources write decimals and letters with these, e.g. 300,a and 122-a
            .replace(',', '.')
            .replace('-', '.')
            .replace(unwantedWhiteSpace, "")
        val numbers = number.findAll(cleanName).toList()
        val withoutTags = unwanted.replace(cleanName, "").takeIf { numbers.size > 1 }
        val tagged = withoutTags?.let { basic.find(it) ?: number.find(it) }

        return (tagged ?: numbers.firstOrNull())?.toRecognizedNumber()
    }

    /**
     * Example: 12.5 -R> 12.5, 12.extra -R> 12.99, 12.a -R> 12a
     */
    private fun MatchResult.toRecognizedNumber(): RecognizedNumber {
        val (whole, decimal, alpha) = destructured
        val value = whole.toDouble() + (decimal.toDoubleOrNull() ?: 0.0)

        return when {
            decimal.isEmpty() && "extra" in alpha -> RecognizedNumber(value + EXTRA)
            decimal.isEmpty() && "omake" in alpha -> RecognizedNumber(value + OMAKE)
            decimal.isEmpty() && "special" in alpha -> RecognizedNumber(value + SPECIAL)
            // Only up to i, like the decimals they used to stand for, since others are rather words like 5v2
            else -> RecognizedNumber(value, alpha.trimStart('.').singleOrNull()?.takeIf { it in 'a'..LAST_LETTER })
        }
    }
}
