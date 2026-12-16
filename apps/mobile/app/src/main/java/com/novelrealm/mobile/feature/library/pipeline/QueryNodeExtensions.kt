// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/library/QueryNodeExtensions.kt.
// Modified for Novel Realm: manga renamed novel; no local source; the text of a field read by its own function; dates
// compared in the device's zone with java.time.
package com.novelrealm.mobile.feature.library.pipeline

import com.novelrealm.mobile.feature.library.search.AndNode
import com.novelrealm.mobile.feature.library.search.ComparisonField
import com.novelrealm.mobile.feature.library.search.ComparisonQueryNode
import com.novelrealm.mobile.feature.library.search.EmptyQueryNode
import com.novelrealm.mobile.feature.library.search.FieldQueryNode
import com.novelrealm.mobile.feature.library.search.GeneralQueryNode
import com.novelrealm.mobile.feature.library.search.NotNode
import com.novelrealm.mobile.feature.library.search.NovelField
import com.novelrealm.mobile.feature.library.search.OrNode
import com.novelrealm.mobile.feature.library.search.QueryNode
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.time.Instant

fun QueryNode.matches(item: LibraryItem): Boolean = when (this) {
    is AndNode -> children.all { it.matches(item) }
    is OrNode -> children.any { it.matches(item) }
    is NotNode -> !child.matches(item)
    is EmptyQueryNode -> true
    is GeneralQueryNode -> matches(item)
    is FieldQueryNode -> matches(item)
    is ComparisonQueryNode -> matches(item)
}

private fun GeneralQueryNode.matches(item: LibraryItem): Boolean {
    val novel = item.libraryNovel.novel

    // A when over every field, so that a field added has to be handled here
    val match = NovelField.entries.filterNot { it.fieldOnly }.any { field ->
        when (field) {
            NovelField.GENRE -> novel.genre?.any { it.contains(value, ignoreCase = true) } ?: false
            NovelField.SOURCE -> item.sourceName.contains(value, ignoreCase = true)
            else -> textOf(field, item)?.contains(value, ignoreCase = true) ?: false
        }
    }

    return if (negated) !match else match
}

private fun FieldQueryNode.matches(item: LibraryItem): Boolean {
    val novel = item.libraryNovel.novel

    val match = when (field) {
        NovelField.GENRE -> novel.genre.orEmpty().let { genres ->
            if (value.isEmpty()) genres.isEmpty() else genres.any { it.contains(value, ignoreCase = true) }
        }
        NovelField.SOURCE_ID -> value.toLongOrNull() == novel.source
        else -> textMatches(textOf(field, item))
    }

    return if (negated) !match else match
}

/** An empty value asks for an empty field, as Mihon's `field:` with nothing after it does. */
private fun FieldQueryNode.textMatches(text: String?): Boolean =
    if (value.isEmpty()) text.isNullOrEmpty() else text?.contains(value, ignoreCase = true) == true

private fun textOf(field: NovelField, item: LibraryItem): String? {
    val novel = item.libraryNovel.novel

    return when (field) {
        NovelField.TITLE -> novel.title
        NovelField.AUTHOR -> novel.author
        NovelField.ARTIST -> novel.artist
        NovelField.DESCRIPTION -> novel.description
        NovelField.NOTES -> novel.notes
        NovelField.LANGUAGE -> item.sourceLanguage
        NovelField.GENRE -> novel.genre?.joinToString()
        NovelField.SOURCE -> item.sourceName
        NovelField.SOURCE_ID -> novel.source.toString()
    }
}

private fun ComparisonQueryNode.matches(item: LibraryItem): Boolean {
    val novel = item.libraryNovel.novel

    val match = when (field) {
        ComparisonField.DATE_ADDED -> compareDates(novel.favoriteAt)
        ComparisonField.NEXT_UPDATE -> compareDates(novel.nextUpdate)
        else -> value.toLongOrNull()?.let { queryComparator.apply(numberOf(field, item), it) } == true
    }

    return if (negated) !match else match
}

private fun numberOf(field: ComparisonField, item: LibraryItem): Long {
    val library = item.libraryNovel

    return when (field) {
        ComparisonField.ID -> library.novel.id
        ComparisonField.FETCH_INTERVAL -> abs(library.novel.fetchInterval).toLong()
        ComparisonField.UNREAD -> item.unreadCount
        ComparisonField.READ -> library.readCount
        ComparisonField.TOTAL -> library.totalChapters
        ComparisonField.DATE_ADDED, ComparisonField.NEXT_UPDATE -> 0L
    }
}

private fun ComparisonQueryNode.compareDates(date: Instant?): Boolean {
    val inputDate = runCatching { LocalDate.parse(value) }.getOrNull()

    if (date == null || inputDate == null) return false

    val novelDate = java.time.Instant.ofEpochMilli(date.toEpochMilliseconds()).atZone(ZoneId.systemDefault())

    return queryComparator.apply(novelDate.toLocalDate(), inputDate)
}
