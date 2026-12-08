package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.PassageReactionResponse

internal fun PassageSocialUiState.withActivity(chapterActivity: ChapterActivityResponse?): PassageSocialUiState =
    chapterActivity?.let {
        copy(activity = it.blocks.associateBy { block -> block.blockIndex }, orphanedComments = it.orphanedComments)
    } ?: this

/** The marks of the chapter as the reader left them. */
internal fun PassageSocialUiState.chapterActivity(): ChapterActivityResponse =
    ChapterActivityResponse(activity.values.sortedBy { it.blockIndex }, orphanedComments)

internal fun Map<Int, BlockActivityResponse>.isReactionAdded(
    blockIndex: Int,
    emoji: String,
    reaction: PassageReactionResponse,
): Boolean {
    val hadBefore = this[blockIndex]?.myReactions?.contains(emoji) == true

    return !hadBefore && emoji in reaction.myReactions
}

internal fun Map<Int, BlockActivityResponse>.withReaction(
    blockIndex: Int,
    reaction: PassageReactionResponse,
): Map<Int, BlockActivityResponse> {
    val block = blockOrEmpty(blockIndex).copy(reactions = reaction.reactions, myReactions = reaction.myReactions)

    return withBlock(block)
}

internal fun Map<Int, BlockActivityResponse>.withCommentCountChange(
    blockIndex: Int,
    change: Int,
): Map<Int, BlockActivityResponse> {
    val previous = blockOrEmpty(blockIndex)
    val count = (previous.commentCount + change).coerceAtLeast(0)

    return withBlock(previous.copy(commentCount = count))
}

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
