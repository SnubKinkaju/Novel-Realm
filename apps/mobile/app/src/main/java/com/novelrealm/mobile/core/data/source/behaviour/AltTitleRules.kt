package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import kotlinx.serialization.Serializable
import org.jsoup.nodes.Element

/**
 * Where a site lists the other titles of a novel, `details.altTitles` in a theme or site file: the own text of the
 * first element of [selector], cut at each match of [split] when the site writes several in one line. The novel page
 * shows them and a migration searches them; the server never stores them.
 */
@Serializable
data class AltTitleRules(val selector: String? = null, val split: String? = null)

/** The other titles of the novel [title] in [page], without the title itself nor a placeholder of [vocabulary]. */
fun AltTitleRules.read(page: Element, title: String, vocabulary: ThemeVocabulary): List<String> {
    val text = selector?.let(page::selectFirst)?.ownText().orEmpty()
    val titles = split?.let { text.split(Regex(it)) } ?: listOf(text)

    return titles.map(String::trim)
        .filter { it.isNotEmpty() && !it.equals(title, ignoreCase = true) && !vocabulary.isPlaceholder(it) }
        .distinct()
}
