package com.novelrealm.mobile.core.data.anchor

import android.util.Log
import com.novelrealm.mobile.core.network.ApiResult

/**
 * Where a passage stands, frozen when a member reacts, comments or quotes there: the hash of its paragraph and of the
 * paragraphs around it. The first paragraph of a chapter has no previous one, the last no next one.
 */
data class AnchorTrio(val textHash: String, val previousHash: String?, val nextHash: String?)

/** The reason of the server's refusal of hashes that are not those of its own text of the paragraph. */
const val PASSAGE_HASH_MISMATCH = "PASSAGE_HASH_MISMATCH"

private const val LOG_TAG = "NovelRealmAnchor"

/**
 * Writes to [log] a send the server refused because the app hashed its paragraph otherwise: the two sides split or
 * hash the chapter differently, which no retry mends. The member sees the error the result carries.
 */
internal fun <T> ApiResult<T>.alsoLogMismatch(chapterId: Long, blockIndex: Int, log: (String) -> Unit): ApiResult<T> =
    also { result ->
        if (result is ApiResult.Error && result.reason == PASSAGE_HASH_MISMATCH) {
            log("Passage hash mismatch on chapter $chapterId block $blockIndex")
        }
    }

/** The log of the device, where a refused anchor is written. */
fun logAnchorMismatch(line: String) {
    Log.w(LOG_TAG, line)
}
