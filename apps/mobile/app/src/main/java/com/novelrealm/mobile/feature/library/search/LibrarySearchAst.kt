// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// domain/src/main/java/mihon/domain/library/model/search/LibrarySearchAst.kt.
// Modified for Novel Realm: manga renamed novel, and Comparator named QueryComparator so that it does not hide
// Kotlin's.
package com.novelrealm.mobile.feature.library.search

/** A field of a novel a query names, by any of its [aliases]; a [fieldOnly] field is never searched by a bare word. */
enum class NovelField(vararg val aliases: String, val fieldOnly: Boolean = false) {
    TITLE("title"),
    AUTHOR("author"),
    ARTIST("artist"),
    DESCRIPTION("description", "desc"),
    GENRE("genre", "tag"),
    SOURCE("source", "src"),
    NOTES("notes", "note"),
    LANGUAGE("language", "lang", fieldOnly = true),
    SOURCE_ID("source_id", "sourceid", "src_id", "srcid", fieldOnly = true),
    ;

    companion object {
        private val lookup = entries.flatMap { field -> field.aliases.map { it.lowercase() to field } }.toMap()

        fun fromString(value: String): NovelField? = lookup[value.lowercase()]
    }
}

/** A number or a date of a novel a query compares, by any of its [aliases]. */
enum class ComparisonField(vararg val aliases: String) {
    ID("id"),
    DATE_ADDED("added"),
    FETCH_INTERVAL("fetchinterval", "fi"),
    NEXT_UPDATE("nextupdate", "nu"),
    UNREAD("unread"),
    READ("read"),
    TOTAL("total"),
    ;

    companion object {
        private val lookup = entries.flatMap { field -> field.aliases.map { it.lowercase() to field } }.toMap()

        fun fromString(value: String): ComparisonField? = lookup[value.lowercase()]
    }
}

enum class QueryComparator(val symbol: String) {
    GTE(">="),
    LTE("<="),
    GT(">"),
    LT("<"),
    EQ("="),
    ;

    fun <T : Comparable<T>> apply(a: T, b: T): Boolean = when (this) {
        GTE -> a >= b
        LTE -> a <= b
        GT -> a > b
        LT -> a < b
        EQ -> a == b
    }

    companion object {
        private val lookup = entries.associateBy { it.symbol }

        fun fromString(value: String): QueryComparator? = lookup[value]
    }
}

sealed interface QueryNode {
    companion object {
        fun from(query: String): QueryNode = LibrarySearchParser(LibrarySearchLexer.tokenize(query)).parse()
    }
}

data class AndNode(val children: List<QueryNode>) : QueryNode

data class OrNode(val children: List<QueryNode>) : QueryNode

data class NotNode(val child: QueryNode) : QueryNode

data object EmptyQueryNode : QueryNode

data class GeneralQueryNode(val value: String, val negated: Boolean) : QueryNode

data class FieldQueryNode(val field: NovelField, val value: String, val negated: Boolean) : QueryNode

data class ComparisonQueryNode(
    val field: ComparisonField,
    val value: String,
    val queryComparator: QueryComparator,
    val negated: Boolean,
) : QueryNode
