package com.novelrealm.mobile.core.data.source.text

import org.jsoup.nodes.Element
import org.jsoup.select.Evaluator
import org.jsoup.select.QueryParser
import org.jsoup.select.Selector

/**
 * A CSS declaration that hides its element: `display: none`, `visibility: hidden`, or a font size or an opacity of
 * zero in any unit, the tricks of the sites that slip decoy text between the paragraphs for copiers to pick up.
 */
private val HIDING = Regex(
    """(?i)display\s*:\s*none|visibility\s*:\s*hidden|""" +
        """(?:font-size|opacity)\s*:\s*0(?:\.0+)?(?:px|em|rem|pt|%)?\s*(?:[;!}]|$)""",
)

private val CSS_COMMENT = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)

/** One rule at the top level of a stylesheet: its selector, such as `.chapter p.decoy`, and its declarations. */
private class CssRule(val selector: String, val declarations: String)

/** Whether an inline [style] hides its element. */
fun hidesElement(style: String): Boolean = HIDING.containsMatchIn(style)

/**
 * What the `<style>` elements of the page of the [body] of a chapter hide, as one evaluator, or null when they hide
 * nothing: those of its head, where Royal Road writes the class of its decoy line, and those beside the chapter. Each
 * rule counts with its whole selector, so that `.dark .light` hides a `.light` inside a `.dark` only, but not the
 * rules of `@media` and the other at-rules, which hold on some screens only, nor a selector jsoup cannot test, such
 * as `p:hover`.
 */
fun hiddenByPageStyles(body: Element): Evaluator? {
    val selectors = body.root().select("style").asSequence()
        .flatMap { rulesOf(it.data()) }
        .filter { HIDING.containsMatchIn(it.declarations) }
        .map(CssRule::selector)
        .filter(::isTestable)
        .toList()

    return selectors.takeIf { it.isNotEmpty() }?.let { QueryParser.parse(it.joinToString(", ")) }
}

private fun isTestable(selector: String): Boolean = selector.isNotEmpty() && try {
    QueryParser.parse(selector)
    true
} catch (_: Selector.SelectorParseException) {
    false
}

/** The rules at the top level of [css], without its comments, its at-rules and what their blocks hold. */
private fun rulesOf(css: String): Sequence<CssRule> = sequence {
    val text = CSS_COMMENT.replace(css, "")
    var start = 0
    var open = text.indexOf('{')

    while (open >= 0) {
        val close = closingBrace(text, open)
        val selector = text.substring(start, open).substringAfterLast(';').trim()

        if (!selector.startsWith('@')) yield(CssRule(selector, text.substring(open + 1, close)))

        start = close + 1
        open = text.indexOf('{', start)
    }
}

/** Where the block that opens at [open] in [text] closes, or the end of [text] when it never does. */
private fun closingBrace(text: String, open: Int): Int {
    var depth = 0

    for (index in open until text.length) {
        when (text[index]) {
            '{' -> depth++
            '}' -> if (--depth == 0) return index
        }
    }

    return text.length
}
