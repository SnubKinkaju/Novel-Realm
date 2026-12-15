package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.EmojiTallyResponse
import com.novelrealm.client.model.PassageActivityResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.mobile.core.data.anchor.AnchorResolution
import com.novelrealm.mobile.core.data.anchor.AnchorTrio
import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.anchor.paragraph
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText

/**
 * The marks of the chapter on the paragraphs the app shows. Each passage the server lists as it was anchored is placed
 * by the [anchors] of the text shown, and those landing on one paragraph add up; the comments of the passages gone are
 * counted apart. Without anchors, or from a memory that kept no passage, the marks stay where the server placed them.
 */
internal fun PassageSocialUiState.withActivity(
    chapterActivity: ChapterActivityResponse?,
    anchors: ChapterAnchors?,
): PassageSocialUiState {
    val response = chapterActivity ?: return this

    return if (anchors == null || response.passages.isEmpty()) {
        copy(
            activity = response.blocks.associateBy { it.blockIndex },
            orphanedComments = response.orphanedComments,
            orphans = emptyList(),
            placed = emptyMap(),
            changed = emptySet(),
        )
    } else {
        withPassages(response.passages, anchors)
    }
}

/** The marks of the [listed] passages, each placed where the [anchors] of the text shown say its paragraph is now. */
private fun PassageSocialUiState.withPassages(
    listed: List<PassageActivityResponse>,
    anchors: ChapterAnchors,
): PassageSocialUiState {
    val resolutions = listed.map { it to anchors.resolve(it.blockIndex, it.trio) }
    val byParagraph = resolutions.mapNotNull { (passage, resolution) -> resolution.paragraph?.let { it to passage } }
        .groupBy({ it.first }, { it.second })
    val moved = resolutions.filter { it.second !is AnchorResolution.Exact }
    val gone = moved.filter { it.second == AnchorResolution.Orphan && it.first.commentCount > 0 }.map { it.first }

    return copy(
        activity = byParagraph.mapValues { (index, passages) -> passages.merged(index) },
        orphanedComments = gone.sumOf { it.commentCount },
        orphans = gone.map { it.stored }.distinct(),
        placed = byParagraph,
        changed = moved.mapNotNull { it.second.paragraph }.toSet(),
    )
}

/**
 * The anchors a touch of [emoji] on [block] sends: those of the passages placed there that hold the member's [emoji],
 * as stored, for each of them to lose it, a former text of the paragraph included; else the paragraph as hashed now,
 * for the emoji to be added. Without the hashes of the chapter, nothing, and the server finds the paragraph by its
 * index.
 */
internal fun PassageSocialUiState.reactionAnchors(block: Int, emoji: String, anchors: ChapterAnchors?):
    List<StoredAnchor> {
    val current = anchors.anchorOf(block) ?: return emptyList()
    val mine = placed[block].orEmpty().filter { emoji in it.myReactions }.map { it.stored }

    return mine.ifEmpty { listOf(StoredAnchor(block, current.textHash, current.previousHash, current.nextHash)) }
}

/**
 * The marks once the server answered the touches of an emoji on [block], one [answers] per passage touched: each
 * replaces the counts of its passage, and the mark adds up those of every passage placed on the paragraph.
 */
private fun PassageSocialUiState.withReactions(
    block: Int,
    answers: List<PassageReactionResponse>,
): PassageSocialUiState {
    val passages = answers.fold(placed[block].orEmpty()) { listed, answer ->
        val stored = StoredAnchor(answer.blockIndex, answer.textHash, answer.prevHash, answer.nextHash)
        val answered = PassageActivityResponse(answer.blockIndex, commentCount = 0, myReactions = answer.myReactions,
            nextHash = answer.nextHash, prevHash = answer.prevHash, reactions = answer.reactions,
            textHash = answer.textHash)

        if (listed.none { it.stored == stored }) listed + answered
        else listed.map { if (it.stored == stored) answered.copy(commentCount = it.commentCount) else it }
    }

    val merged = passages.merged(block)
    val mark = activity.blockOrEmpty(block).copy(reactions = merged.reactions, myReactions = merged.myReactions)

    return copy(placed = placed + (block to passages), activity = activity.withBlock(mark))
}

/** The marks of the chapter as the reader left them. */
internal fun PassageSocialUiState.chapterActivity(): ChapterActivityResponse =
    ChapterActivityResponse(
        blocks = activity.values.sortedBy { it.blockIndex },
        orphanedComments = orphanedComments,
        passages = emptyList(),
    )

/**
 * The state once the server answered the touches of [emoji] on [block]: the answered passages counted again, the rain
 * played when the emoji was added, and the first failure shown.
 */
internal fun PassageSocialUiState.afterReactions(
    block: Int,
    emoji: String,
    results: List<ApiResult<PassageReactionResponse>>,
): PassageSocialUiState {
    val answers = results.mapNotNull { it.dataOrNull() }
    val failure = results.filterIsInstance<ApiResult.Error>().firstOrNull()
    val hadBefore = activity[block]?.myReactions?.contains(emoji) == true
    val added = !hadBefore && answers.any { emoji in it.myReactions }
    val answered = if (answers.isEmpty()) this else withReactions(block, answers)

    return answered.copy(
        celebration = if (added) emoji else celebration,
        reactionError = failure?.toUiText() ?: reactionError,
    )
}

internal fun Map<Int, BlockActivityResponse>.withCommentCountChange(
    blockIndex: Int,
    change: Int,
): Map<Int, BlockActivityResponse> {
    val previous = blockOrEmpty(blockIndex)
    val count = (previous.commentCount + change).coerceAtLeast(0)

    return withBlock(previous.copy(commentCount = count))
}

private val PassageActivityResponse.trio: AnchorTrio get() = AnchorTrio(textHash, prevHash, nextHash)

/** The passage as stored, by the index it was written at and its hashes. */
internal val PassageActivityResponse.stored: StoredAnchor
    get() = StoredAnchor(blockIndex, textHash, prevHash, nextHash)

/** The passages landing on the paragraph at [index] as one mark: their counts added, the emojis most used first. */
private fun List<PassageActivityResponse>.merged(index: Int): BlockActivityResponse {
    val counts = flatMap { it.reactions }.groupBy({ it.emoji }, { it.count }).mapValues { it.value.sum() }

    return BlockActivityResponse(
        blockIndex = index,
        commentCount = sumOf { it.commentCount },
        myReactions = flatMap { it.myReactions }.distinct(),
        reactions = counts.entries.sortedWith(MOST_USED_FIRST).map {
            EmojiTallyResponse(count = it.value, emoji = it.key)
        },
    )
}

/** The server's order of the emojis of a passage, which a mark merged from several keeps. */
private val MOST_USED_FIRST = compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }

private fun Map<Int, BlockActivityResponse>.blockOrEmpty(blockIndex: Int): BlockActivityResponse =
    this[blockIndex]?.copy(blockIndex = blockIndex)
        ?: BlockActivityResponse(blockIndex, commentCount = 0, myReactions = emptyList(), reactions = emptyList())

private fun Map<Int, BlockActivityResponse>.withBlock(
    block: BlockActivityResponse,
): Map<Int, BlockActivityResponse> =
    if (block.reactions.isEmpty() && block.commentCount == 0L) {
        this - block.blockIndex
    } else {
        this + (block.blockIndex to block)
    }
