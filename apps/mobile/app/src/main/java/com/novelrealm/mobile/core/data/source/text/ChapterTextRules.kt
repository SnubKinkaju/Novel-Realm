package com.novelrealm.mobile.core.data.source.text

import kotlinx.serialization.Serializable

/** The least text a chapter without an image holds: shorter is a challenge, a notice or a changed page. */
private const val MINIMUM_TEXT_LENGTH = 200

/**
 * Where the text of a chapter is in its page, `content` in a theme or site file: the first of [bodySelectors] that
 * holds, once [cleanup] ran, at least [minimumTextLength] characters of text, or less with an image, read from the
 * first of [imageAttributes] it carries. A page matching [lockedSelector] is a locked chapter, whatever it shows.
 */
@Serializable
data class ChapterTextRules(
    val bodySelectors: List<String> = emptyList(),
    val minimumTextLength: Int = MINIMUM_TEXT_LENGTH,
    val imageAttributes: List<String> = listOf("data-src", "data-lazy-src", "data-cfsrc", "src"),
    val lockedSelector: String? = null,
    val cleanup: CleanupRules = CleanupRules(),
)

/**
 * What is taken out of the body of a chapter before it is read, in one walk of it: the elements that never hold text,
 * the advertising and share blocks, the hidden and decoy text, the watermarks, the elements hidden by their inline
 * style or by a rule of the `<style>` elements of the page, outside `@media`; then, in the text, the invisible
 * characters and the [promotionalPatterns] a site opts in to, regular expressions such as `read more at example.org`.
 */
@Serializable
data class CleanupRules(
    val removeElements: List<String> = listOf("script", "style", "noscript", "iframe", "form", "button", "svg"),
    val removeAds: List<String> = listOf(
        "ins",
        ".adsbygoogle",
        ".code-block",
        "[class^=ad-]",
        "[class*=' ad-']",
        ".sharedaddy",
        ".jp-relatedposts",
        ".ezoic-ad",
    ),
    val hiddenSelectors: List<String> = listOf("[hidden]", "[aria-hidden=true]", "[inert]", ".sr-only"),
    val watermarks: List<String> = listOf(".watermark", ".watermark-hidden", "[data-watermark]"),
    val hiddenInlineStyles: Boolean = true,
    val hiddenByPageStyles: Boolean = true,
    val stripInvisibleCharacters: Boolean = true,
    val promotionalPatterns: List<String> = emptyList(),
)
