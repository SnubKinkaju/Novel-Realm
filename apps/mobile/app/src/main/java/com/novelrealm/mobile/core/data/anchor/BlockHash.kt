package com.novelrealm.mobile.core.data.anchor

import com.novelrealm.mobile.core.ui.readertext.isServerWhitespace
import java.security.MessageDigest

/**
 * The hash of a paragraph, the server's `ChapterCatalogService.hashBlock` bit for bit: the paragraph stripped, each run
 * of ASCII whitespace made one space, then the first 16 hexadecimal characters of the SHA-256 of its UTF-8 bytes. It is
 * blind to spacing and to nothing else: a no-break space, an ideographic space or an accent changes it.
 */
fun blockHash(block: String): String {
    val normalized = collapseAsciiWhitespace(block.trim(::isServerWhitespace))
    val digest = MessageDigest.getInstance(HASH_ALGORITHM).digest(normalized.toByteArray(Charsets.UTF_8))

    return digest.toHexString().take(BLOCK_HASH_LENGTH)
}

/** The hash of a passage over several paragraphs, the server's `PassageAnchorService.rangeHash`: of their hashes. */
fun rangeHash(blockHashes: List<String>): String = blockHash(blockHashes.joinToString(separator = ""))

/**
 * Java's `replaceAll("\\s+", " ")`, whose `\s` names the six ASCII whitespace characters only. Android's regular
 * expressions are ICU's, whose `\s` also takes the Unicode spaces, so the collapse is written out.
 */
private fun collapseAsciiWhitespace(text: String): String = buildString(text.length) {
    var inWhitespace = false

    for (char in text) {
        val whitespace = char in ASCII_WHITESPACE

        if (!whitespace) append(char) else if (!inWhitespace) append(SINGLE_SPACE)
        inWhitespace = whitespace
    }
}

private const val HASH_ALGORITHM = "SHA-256"

private const val BLOCK_HASH_LENGTH = 16

private const val ASCII_WHITESPACE = " \t\n\u000B\u000C\r"

private const val SINGLE_SPACE = ' '
