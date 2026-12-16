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
// domain/src/main/java/mihon/domain/library/model/search/LibrarySearchLexer.kt.
// Modified for Novel Realm: each kind of token read by its own function, with no non-null assertion.
package com.novelrealm.mobile.feature.library.search

/** Cuts a query of the library into its operators, its fields and its words, quoted or not. */
object LibrarySearchLexer {

    private val regex = Regex(
        """
            # Operators
            (?<LParen> \( )|
            (?<RParen> \) )|
            (?<NOT> -(?![\s,]) )|
            (?<OR> \|\| )|
            (?<AND> && )|

            # Comparison fields
            (?<CompField> [a-zA-Z_][a-zA-Z0-9_]* )
            (?<Comparator> >=|<=|>|<|= )
            (?: " (?<CompValQuoted> [^"]* ) " | ' (?<CompValSingleQuoted> [^']* ) ' | (?<CompVal> [^\s,()]+ ))|

            # Key-Value fields
            (?<Field> [a-zA-Z_][a-zA-Z0-9_]* ) :
            (?: " (?<FieldValQuoted> [^"]* ) " | ' (?<FieldValSingleQuoted> [^']* ) ' | (?<FieldVal> [^\s,()]+ ))|

            # General catch-all
            (?: " (?<GeneralQuoted> [^"]* ) " | ' (?<GeneralSingleQuoted> [^']* ) ' | (?<General> [^\s,()]+ ))|

            # Separator
            (?<Separator> [\s,]+ )
        """.trimIndent(),
        RegexOption.COMMENTS,
    )

    sealed interface Token {
        data object LParen : Token
        data object RParen : Token
        data object And : Token
        data object Or : Token
        data object Not : Token
        data class CompField(val field: String, val comparator: String, val value: String) : Token
        data class Field(val field: String, val value: String) : Token
        data class General(val value: String) : Token
    }

    fun tokenize(input: String): List<Token> = regex.findAll(input).mapNotNull { tokenOf(it.groups) }.toList()

    private fun tokenOf(groups: MatchGroupCollection): Token? = when {
        groups["Separator"] != null -> null
        groups["AND"] != null -> Token.And
        groups["OR"] != null -> Token.Or
        groups["NOT"] != null -> Token.Not
        groups["LParen"] != null -> Token.LParen
        groups["RParen"] != null -> Token.RParen
        groups["CompField"] != null -> comparison(groups)
        groups["Field"] != null -> field(groups)
        else -> Token.General(groups.first("GeneralQuoted", "GeneralSingleQuoted", "General"))
    }

    private fun comparison(groups: MatchGroupCollection) = Token.CompField(
        field = groups.first("CompField"),
        comparator = groups.first("Comparator"),
        value = groups.first("CompValQuoted", "CompValSingleQuoted", "CompVal"),
    )

    private fun field(groups: MatchGroupCollection) = Token.Field(
        field = groups.first("Field"),
        value = groups.first("FieldValQuoted", "FieldValSingleQuoted", "FieldVal"),
    )

    /** The value of the first of [names] the match holds: a quoted value holds the text between its quotes. */
    private fun MatchGroupCollection.first(vararg names: String): String =
        names.firstNotNullOfOrNull { this[it]?.value }.orEmpty()
}
