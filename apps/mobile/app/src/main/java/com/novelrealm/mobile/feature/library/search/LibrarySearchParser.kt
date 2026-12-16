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
// domain/src/main/java/mihon/domain/library/model/search/LibrarySearchParser.kt.
// Modified for Novel Realm: a group and a single token read by their own functions.
package com.novelrealm.mobile.feature.library.search

import com.novelrealm.mobile.feature.library.search.LibrarySearchLexer.Token

/** Mihon's parser of the library search: `||` binds looser than `&&` or a space, `-` negates, brackets group. */
class LibrarySearchParser(private val tokens: List<Token>) {
    private var index = 0

    private fun peek(): Token? = tokens.getOrNull(index)

    private fun advance(): Token? = tokens.getOrNull(index++)

    fun parse(): QueryNode {
        if (tokens.isEmpty()) return AndNode(emptyList())

        return parseOr()
    }

    private fun parseOr(): QueryNode {
        val nodes = mutableListOf(parseAnd())

        while (peek() is Token.Or) {
            advance()
            nodes.add(parseAnd())
        }

        return nodes.singleOrNull() ?: OrNode(nodes)
    }

    private fun parseAnd(): QueryNode {
        val nodes = mutableListOf<QueryNode>()

        while (index < tokens.size && peek() !is Token.Or && peek() !is Token.RParen) {
            if (peek() is Token.And) advance()

            nodes.add(parseTerm())
        }

        val filteredNodes = nodes.filter { it !is EmptyQueryNode }

        return when {
            filteredNodes.isEmpty() -> EmptyQueryNode
            filteredNodes.size == 1 -> filteredNodes.first()
            else -> AndNode(filteredNodes)
        }
    }

    private fun parseTerm(): QueryNode {
        var negated = false

        while (peek() is Token.Not) {
            advance()
            negated = !negated
        }

        if (peek() is Token.LParen) return parseGroup(negated)

        return termOf(advance(), negated)
    }

    private fun parseGroup(negated: Boolean): QueryNode {
        advance()

        val subTree = parseOr()

        if (peek() is Token.RParen) advance()

        return if (negated) NotNode(subTree) else subTree
    }

    private fun termOf(token: Token?, negated: Boolean): QueryNode = when (token) {
        is Token.General -> GeneralQueryNode(token.value, negated)
        is Token.Field -> NovelField.fromString(token.field)?.let { FieldQueryNode(it, token.value, negated) }
            ?: GeneralQueryNode("${token.field}:${token.value}", negated)
        is Token.CompField -> comparisonOf(token, negated)
        else -> EmptyQueryNode
    }

    private fun comparisonOf(token: Token.CompField, negated: Boolean): QueryNode {
        val field = ComparisonField.fromString(token.field)
        val comparator = QueryComparator.fromString(token.comparator)

        if (field == null || comparator == null) {
            return GeneralQueryNode("${token.field}${token.comparator}${token.value}", negated)
        }

        return ComparisonQueryNode(field, token.value, comparator, negated)
    }
}
