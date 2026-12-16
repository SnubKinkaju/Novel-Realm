package com.novelrealm.mobile.feature.library.search

import com.novelrealm.mobile.feature.library.search.LibrarySearchLexer.Token
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchParserTest {

    @Test
    fun theLexerCutsOperatorsFieldsComparisonsAndQuotedWords() {
        assertEquals(
            listOf(Token.LParen, Token.Field("title", "dark sky"), Token.Or, Token.Not, Token.General("tag"),
                Token.RParen, Token.And, Token.CompField("unread", ">=", "3"), Token.General("two words")),
            LibrarySearchLexer.tokenize("""(title:"dark sky" || -tag) && unread>=3 'two words'"""),
        )
    }

    @Test
    fun aSpaceAndTwoAmpersandsJoinTermsAndTwoBarsBindLooser() {
        assertEquals(
            OrNode(listOf(AndNode(listOf(GeneralQueryNode("a", false), GeneralQueryNode("b", false))),
                GeneralQueryNode("c", false))),
            QueryNode.from("a && b || c"),
        )

        assertEquals(AndNode(listOf(GeneralQueryNode("a", false), GeneralQueryNode("b", false))), QueryNode.from("a b"))
    }

    @Test
    fun aMinusNegatesATermAndABracketedGroup() {
        assertEquals(GeneralQueryNode("a", true), QueryNode.from("-a"))
        assertEquals(GeneralQueryNode("a", false), QueryNode.from("--a"))
        assertEquals(NotNode(OrNode(listOf(GeneralQueryNode("a", false), GeneralQueryNode("b", false)))),
            QueryNode.from("-(a || b)"))
    }

    @Test
    fun aKnownFieldOrComparisonIsReadAndAnUnknownOneStaysAWord() {
        assertEquals(FieldQueryNode(NovelField.GENRE, "magic", false), QueryNode.from("tag:magic"))
        assertEquals(ComparisonQueryNode(ComparisonField.TOTAL, "100", QueryComparator.LT, true),
            QueryNode.from("-total<100"))
        assertEquals(GeneralQueryNode("color:red", false), QueryNode.from("color:red"))
        assertEquals(GeneralQueryNode("size>2", false), QueryNode.from("size>2"))
    }

    @Test
    fun anEmptyQueryMatchesEverything() {
        assertEquals(AndNode(emptyList()), QueryNode.from(""))
        assertEquals(EmptyQueryNode, QueryNode.from("()"))
    }
}
