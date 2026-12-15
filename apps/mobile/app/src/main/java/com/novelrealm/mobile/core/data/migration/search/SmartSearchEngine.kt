// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/list/search/BaseSmartSearchEngine.kt
// and SmartSourceSearchEngine.kt.
// Modified for Novel Realm: the alternative titles the old source lists are searched beside the title, and a result
// scores its best similarity to any of them; a title in another script keeps its letters in the deep search.
package com.novelrealm.mobile.core.data.migration.search

import com.aallam.similarity.NormalizedLevenshtein
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope

/** The first page of a search of a source for a query. */
typealias SearchAction = suspend (query: String) -> List<SNovel>

private const val MIN_ELIGIBLE_THRESHOLD = 0.4
private const val SHORT_TITLE = 5
private const val OPENING = "([<{"
private const val CLOSING = ")]}>"

private val titleRegex = Regex("[^a-zA-Z0-9- ]")
private val titleLettersRegex = Regex("[^\\p{L}0-9- ]")
private val consecutiveSpacesRegex = Regex(" +")
private val chapterRefCyrillicRegex = Regex("""((- часть|- глава) \d*)""")

/**
 * Mihon's smart search: the novel of a source that stands for the one migrated, found by its titles. The regular
 * search asks each title as it is; the deep search asks the cleaned title, its two longest words, its longest word,
 * its first two words and its first word, then each cleaned alternative title. A result scores the normalized
 * Levenshtein similarity of its title to the closest of ours, and the best one at [MIN_ELIGIBLE_THRESHOLD] or above
 * wins; when one query brings one result, that result is taken. [extraQuery] is appended to every query.
 */
class SmartSearchEngine(private val extraQuery: String?, private val ioDispatcher: CoroutineDispatcher) {
    private val levenshtein = NormalizedLevenshtein()

    suspend fun regularSearch(search: SearchAction, titles: List<String>): SNovel? {
        val queries = titles.map(String::trim).filter(String::isNotEmpty).distinct()

        return baseSearch(search, queries) { result -> queries.maxOf { levenshtein.similarity(it, result.title) } }
    }

    suspend fun deepSearch(search: SearchAction, titles: List<String>): SNovel? {
        val cleaned = titles.map(::cleanDeepSearchTitle).filter(String::isNotEmpty).distinct()
        val queries = cleaned.firstOrNull()?.let { (deepSearchQueries(it) + cleaned.drop(1)).distinct() }.orEmpty()

        return baseSearch(search, queries) { result ->
            val title = cleanDeepSearchTitle(result.title)

            cleaned.maxOf { levenshtein.similarity(it, title) }
        }
    }

    private suspend fun baseSearch(search: SearchAction, queries: List<String>, distance: (SNovel) -> Double): SNovel? {
        val eligible = supervisorScope {
            queries.map { query ->
                async(ioDispatcher) {
                    val candidates = search(listOfNotNull(query, extraQuery?.takeIf(String::isNotBlank))
                        .joinToString(" "))
                    val ranked = queries.size > 1 || candidates.size > 1

                    candidates.map { SearchEntry(it, if (ranked) distance(it) else 1.0) }
                        .filter { it.distance >= MIN_ELIGIBLE_THRESHOLD }
                }
            }.awaitAll().flatten()
        }

        return eligible.maxByOrNull { it.distance }?.entry
    }
}

private data class SearchEntry(val entry: SNovel, val distance: Double)

/**
 * The title without what brackets hold, a Russian chapter reference, its signs and its extra spaces, in lower case.
 * Mihon keeps the letters of other scripts only for a title it finds suspiciously short; here, too, for a title that
 * the Latin letters alone would empty, as the alternative titles in other scripts are.
 */
internal fun cleanDeepSearchTitle(title: String): String {
    val lower = title.lowercase()
    val forward = removeTextInBrackets(lower, readForward = true)
    val bracketless = if (forward.length <= SHORT_TITLE) removeTextInBrackets(lower, readForward = false) else forward
    val unreferenced = bracketless.replace(chapterRefCyrillicRegex, " ").trim()
    val latin = unreferenced.replace(titleRegex, " ")
    val kept = if (latin.collapsed().length <= SHORT_TITLE) unreferenced.replace(titleLettersRegex, " ") else latin

    return kept.trim().replace(" - ", " ").collapsed()
}

/** The text outside brackets, read from its end when [readForward] is false, for a title that opens with them. */
internal fun removeTextInBrackets(text: String, readForward: Boolean): String {
    val opening = if (readForward) OPENING else CLOSING
    val closing = if (readForward) CLOSING else OPENING
    val kept = StringBuilder()
    var depth = 0

    for (char in if (readForward) text else text.reversed()) {
        when {
            char in opening -> depth++
            char in closing -> depth = (depth - 1).coerceAtLeast(0)
            depth == 0 -> kept.append(char)
        }
    }

    return if (readForward) kept.toString() else kept.reverse().toString()
}

/** The cleaned title, its two longest words, its longest word, its first two words and its first word. */
internal fun deepSearchQueries(cleanedTitle: String): List<String> {
    val words = cleanedTitle.split(" ")
    val longest = words.sortedByDescending { it.length }

    return listOf(listOf(cleanedTitle), longest.take(2), longest.take(1), words.take(2), words.take(1))
        .map { it.joinToString(" ").trim() }
        .distinct()
}

private fun String.collapsed(): String = replace(consecutiveSpacesRegex, " ").trim()
