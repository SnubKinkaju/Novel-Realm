package com.novelrealm.mobile.core.data.source.text

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor

private const val NO_BREAK_SPACE = '\u00A0'

/** The elements that end a line of text: a paragraph, a heading, a list item, a break, and the boxes around them. */
private val BLOCKS = setOf(
    "address", "article", "aside", "blockquote", "br", "center", "dd", "div", "dl", "dt", "figcaption", "figure",
    "footer", "h1", "h2", "h3", "h4", "h5", "h6", "header", "hr", "li", "main", "nav", "ol", "p", "pre", "section",
    "table", "td", "th", "tr", "ul",
)

/** The white space of HTML, which a browser shows as one space. */
private val HTML_SPACE = Regex("""[ \t\n\r\u000C]+""")

/**
 * The invisible characters sites hide watermarks in: zero-width spaces and marks, word joiners, directional marks
 * and overrides, the byte-order mark, the soft hyphen and variation selectors, and the Unicode tags. The zero-width
 * joiner and non-joiner stay, as scripts and emoji need them.
 */
private val INVISIBLE = Regex(
    """[\u200B\u200E\u200F\u2060-\u2064\u202A-\u202E\u061C\uFEFF\u00AD\uFE00-\uFE0F""" +
        """\x{E0000}-\x{E007F}\x{E0100}-\x{E01EF}]""",
)

/**
 * The paragraphs of [body], one per line its blocks and breaks make, trimmed, without the invisible characters when
 * [stripInvisible], without what [promotional] matches, and without the empty ones.
 */
fun paragraphsOf(body: Element, stripInvisible: Boolean, promotional: List<Regex>): List<String> =
    linesOf(body).asSequence()
        .map { it.replace(NO_BREAK_SPACE, ' ') }
        .map { if (stripInvisible) it.replace(INVISIBLE, "") else it }
        .map { line -> promotional.fold(line) { text, pattern -> text.replace(pattern, "") } }
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toList()

private fun linesOf(body: Element): List<String> {
    val text = StringBuilder()

    NodeTraversor.traverse(
        object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                if (node is TextNode) text.append(HTML_SPACE.replace(node.wholeText, " "))

                if (node.isBlock()) text.append('\n')
            }

            override fun tail(node: Node, depth: Int) {
                if (node.isBlock()) text.append('\n')
            }
        },
        body,
    )

    return text.lines()
}

private fun Node.isBlock(): Boolean = this is Element && normalName() in BLOCKS
