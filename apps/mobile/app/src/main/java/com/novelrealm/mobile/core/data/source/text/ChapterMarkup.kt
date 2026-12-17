package com.novelrealm.mobile.core.data.source.text

import org.jsoup.Jsoup

/**
 * A tag of text a body may carry, with attributes that have values; any other angle bracket is the text's own, as in
 * `<Skill Acquired>` or `<I am here>`.
 */
private const val TEXT_TAG = "/?(?:p|br|strong|b|em|i|u|s|span|div|h[1-6]|hr|blockquote|sup|sub|small|center)" +
    """(?:\s+[a-zA-Z-]+=(?:"[^"]*"|'[^']*'|[^\s"'<>]+))*\s*/?>"""

private val MARKUP = Regex("<$TEXT_TAG", RegexOption.IGNORE_CASE)

private val TEXT_BRACKET = Regex("<(?!$TEXT_TAG)", RegexOption.IGNORE_CASE)

/**
 * The text of the chapter: its body as the site serves it, unless the body carries markup, as `<strong>` around a
 * heading, which is then read as HTML, each of its lines a paragraph, so that no tag shows as text.
 */
internal fun readableChapterBody(body: String): String {
    if (!MARKUP.containsMatchIn(body)) return body

    val lines = body.replace(TEXT_BRACKET, "&lt;").replace("\r\n", "\n").replace("\n", "<br>")

    return paragraphsOf(Jsoup.parseBodyFragment(lines).body(), stripInvisible = false, promotional = emptyList())
        .joinToString("\n")
}
