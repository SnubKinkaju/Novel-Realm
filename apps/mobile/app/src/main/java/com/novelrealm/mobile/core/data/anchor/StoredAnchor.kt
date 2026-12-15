package com.novelrealm.mobile.core.data.anchor

import com.novelrealm.client.model.AnnotationAnchorResponse
import com.novelrealm.client.model.QuoteAnchorResponse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The anchor of a reaction, a comment or a quote as the server keeps it, for the app to place on its own text: the
 * index of its paragraph when written, a hint only, the hashes of that paragraph and of its neighbours, and for a
 * passage over several paragraphs their number and the hash of their range. [excerpt] is what a comment kept of its
 * paragraph, shown when the passage is gone.
 */
@Serializable
data class StoredAnchor(
    val blockIndex: Int,
    val textHash: String,
    val previousHash: String? = null,
    val nextHash: String? = null,
    val blockCount: Int = 1,
    val rangeHash: String? = null,
    val excerpt: String? = null,
) {
    val trio: AnchorTrio get() = AnchorTrio(textHash, previousHash, nextHash)

    /** The anchor as a navigation argument carries it, which [decode] reads back. */
    fun encode(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun of(anchor: AnnotationAnchorResponse) = StoredAnchor(anchor.blockIndex, anchor.textHash, anchor.prevHash,
            anchor.nextHash, anchor.blockCount, anchor.rangeHash, anchor.excerpt)

        fun of(anchor: QuoteAnchorResponse) = StoredAnchor(anchor.blockIndex, anchor.textHash, anchor.prevHash,
            anchor.nextHash, anchor.blockCount, anchor.rangeHash)

        /** The anchor [encode] wrote; null for any other text, which no anchor is read from. */
        fun decode(encoded: String): StoredAnchor? =
            runCatching { Json.decodeFromString(serializer(), encoded) }.getOrNull()
    }
}
