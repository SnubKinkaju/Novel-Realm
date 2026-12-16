package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.EmojiTallyResponse
import com.novelrealm.client.model.PageResponseQuoteResponse
import com.novelrealm.client.model.PassageActivityResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.data.anchor.AnchorTrio

private const val CREATED_AT = "2026-01-01T00:00:00Z"
private const val QUOTE_PAGE_SIZE = 20

/**
 * A comment of [id], written by the reader of the same id, with no pseudo, no reaction and no vote: a test copies in
 * what it looks at.
 */
fun passageComment(
    id: Long,
    body: String = "",
    replies: List<PassageCommentResponse> = emptyList(),
): PassageCommentResponse = PassageCommentResponse(
    avatarUrl = null,
    body = body,
    createdAt = CREATED_AT,
    dislikes = 0,
    gifHeight = null,
    gifId = null,
    gifPreviewUrl = null,
    gifUrl = null,
    gifWidth = null,
    id = id,
    likes = 0,
    mentions = emptyList(),
    mine = false,
    myReactions = emptyList(),
    myVote = 0,
    pseudo = null,
    reactions = emptyList(),
    replies = replies,
    spoiler = false,
    userId = id,
)

fun emojiTally(emoji: String, count: Long): EmojiTallyResponse = EmojiTallyResponse(count = count, emoji = emoji)

fun blockActivity(
    blockIndex: Int,
    commentCount: Long = 0,
    reactions: List<EmojiTallyResponse> = emptyList(),
    myReactions: List<String> = emptyList(),
): BlockActivityResponse = BlockActivityResponse(
    blockIndex = blockIndex,
    commentCount = commentCount,
    myReactions = myReactions,
    reactions = reactions,
)

fun chapterActivity(
    blocks: List<BlockActivityResponse> = emptyList(),
    orphanedComments: Long = 0,
    passages: List<PassageActivityResponse> = emptyList(),
) = ChapterActivityResponse(blocks = blocks, orphanedComments = orphanedComments, passages = passages)

/** The activity of a passage written as [anchor] says on the paragraph then at [blockIndex]. */
fun passageActivity(
    blockIndex: Int,
    anchor: AnchorTrio,
    commentCount: Long = 0,
    reactions: List<EmojiTallyResponse> = emptyList(),
): PassageActivityResponse = PassageActivityResponse(
    blockIndex = blockIndex,
    commentCount = commentCount,
    myReactions = emptyList(),
    nextHash = anchor.nextHash,
    prevHash = anchor.previousHash,
    reactions = reactions,
    textHash = anchor.textHash,
)

fun passageReaction(
    blockIndex: Int,
    myReactions: List<String> = emptyList(),
    reactions: List<EmojiTallyResponse> = emptyList(),
): PassageReactionResponse = PassageReactionResponse(
    blockIndex = blockIndex,
    myReactions = myReactions,
    nextHash = null,
    prevHash = null,
    reactions = reactions,
    textHash = "",
)

/** A quote of chapter 1 of an untitled novel, taken at a fixed instant. */
fun quote(id: Long, novelId: Long, chapterId: Long, quotedText: String = ""): QuoteResponse = QuoteResponse(
    chapterId = chapterId,
    chapterNumber = 1,
    chapterTitle = "",
    createdAt = CREATED_AT,
    id = id,
    novelCoverUrl = null,
    novelId = novelId,
    novelTitle = "",
    publishedPostId = null,
    quotedText = quotedText,
    card = null,
    novelAuthor = null,
    spoiler = false,
    chapterRef = null,
    novelRef = null,
)

fun quotePage(
    content: List<QuoteResponse> = emptyList(),
    page: Int = 0,
    totalElements: Long = 0,
    totalPages: Int = 0,
): PageResponseQuoteResponse = PageResponseQuoteResponse(
    content = content,
    page = page,
    propertySize = QUOTE_PAGE_SIZE,
    totalElements = totalElements,
    totalPages = totalPages,
)
