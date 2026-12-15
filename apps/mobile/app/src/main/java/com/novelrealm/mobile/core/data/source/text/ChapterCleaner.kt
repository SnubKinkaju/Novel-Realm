package com.novelrealm.mobile.core.data.source.text

import org.jsoup.nodes.Comment
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.select.Evaluator
import org.jsoup.select.NodeFilter
import org.jsoup.select.NodeFilter.FilterResult
import org.jsoup.select.NodeTraversor
import org.jsoup.select.QueryParser

/**
 * Takes out of the body of a chapter what is not its text, as [rules] say, in one walk of the body that never enters
 * what it takes out. Its selectors make one evaluator, so a selector that does not parse fails here and a broken file
 * never reaches a page. The body itself is never taken out, whatever it matches: a selector only removes what the
 * body holds, though it may name what surrounds the body.
 */
class ChapterCleaner(private val rules: CleanupRules) {

    private val removed: Evaluator? =
        anyOf(rules.removeElements + rules.removeAds + rules.hiddenSelectors + rules.watermarks)

    /** Cleans [body] in place. */
    fun clean(body: Element) {
        val hiddenByPage = if (rules.hiddenByPageStyles) hiddenByPageStyles(body) else null

        NodeTraversor.filter(Removal(body, listOfNotNull(removed, hiddenByPage)), body)
    }

    /** The walk that takes out the comments and what [evaluators] match or an inline style hides, but the [body]. */
    private inner class Removal(private val body: Element, private val evaluators: List<Evaluator>) : NodeFilter {

        private val root = body.root()

        override fun head(node: Node, depth: Int): FilterResult = when {
            node is Comment -> FilterResult.REMOVE
            node !is Element || node === body -> FilterResult.CONTINUE
            evaluators.any { it.matches(root, node) } || hiddenInline(node) -> FilterResult.REMOVE
            else -> FilterResult.CONTINUE
        }

        private fun hiddenInline(element: Element): Boolean =
            rules.hiddenInlineStyles && element.hasAttr("style") && hidesElement(element.attr("style"))
    }
}

/** One evaluator for what any of [selectors] matches, as keiyoushi joins its selectors, or null without one. */
private fun anyOf(selectors: List<String>): Evaluator? =
    selectors.takeIf { it.isNotEmpty() }?.let { QueryParser.parse(it.joinToString(", ")) }
