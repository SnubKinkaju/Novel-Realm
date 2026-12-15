package com.novelrealm.mobile.core.data.source.text

import com.novelrealm.mobile.core.data.source.behaviour.imageOf
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.select.Evaluator
import org.jsoup.select.QueryParser

/** One element that may be the body of a chapter, cleaned: its paragraphs and whether it shows an image. */
private class Candidate(val paragraphs: List<String>, val hasImage: Boolean) {
    val length: Int get() = paragraphs.sumOf(String::length)
}

/**
 * Reads the text of a chapter from its page as [rules] say: the first of the body selectors that holds a chapter once
 * cleaned, its paragraphs separated by line breaks. The bodies are cleaned one at a time, and the reading stops at
 * the first that holds one. It never answers an empty chapter: a page that matches the locked selector is a locked
 * chapter whatever it shows, and a page without the text fails with a [ChapterTextException] that says why, missing,
 * too short or made of images.
 */
class ChapterBodyReader(private val rules: ChapterTextRules) {

    private val cleaner = ChapterCleaner(rules.cleanup)
    private val bodies: List<Evaluator> = rules.bodySelectors.map(QueryParser::parse)
    private val locked: Evaluator? = rules.lockedSelector?.let(QueryParser::parse)
    private val promotional = rules.cleanup.promotionalPatterns.map(::Regex)

    /** The text of the chapter at [url], read from [document], its page. */
    fun read(document: Document, url: String): String {
        if (locked != null && document.selectFirst(locked) != null) throw ChapterTextException.Locked(url)

        val tried = mutableListOf<Candidate>()
        val body = candidatesOf(document).onEach(tried::add).firstOrNull(::holdsAChapter)

        return body?.paragraphs?.joinToString("\n") ?: throw failure(url, tried)
    }

    private fun candidatesOf(document: Document): Sequence<Candidate> =
        bodies.asSequence().flatMap { document.select(it) }.distinct().map(::candidate)

    private fun holdsAChapter(candidate: Candidate): Boolean =
        candidate.paragraphs.isNotEmpty() && (candidate.length >= rules.minimumTextLength || candidate.hasImage)

    private fun failure(url: String, tried: List<Candidate>): ChapterTextException {
        val text = tried.firstOrNull { it.paragraphs.isNotEmpty() }

        return when {
            text != null -> ChapterTextException.TooShort(url, text.length)
            tried.any(Candidate::hasImage) -> ChapterTextException.ImagesOnly(url)
            else -> ChapterTextException.Missing(url)
        }
    }

    private fun candidate(element: Element): Candidate {
        cleaner.clean(element)

        val paragraphs = paragraphsOf(element, rules.cleanup.stripInvisibleCharacters, promotional)
        val hasImage = element.select("img").any { imageOf(it, rules.imageAttributes) != null }

        return Candidate(paragraphs, hasImage)
    }
}
