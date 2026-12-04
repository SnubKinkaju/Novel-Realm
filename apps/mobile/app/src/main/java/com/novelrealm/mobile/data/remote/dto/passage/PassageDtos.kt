package com.novelrealm.mobile.data.remote.dto.passage

import com.novelrealm.mobile.data.remote.dto.discussion.MentionDto
import kotlinx.serialization.Serializable

/** The block index a response carries when it names no block. */
const val NO_BLOCK_INDEX = -1

@Serializable
data class EmojiTallyDto(
    val emoji: String = "",
    val count: Long = 0,
)

/**
 * The activity of a block, as the margin shows it. A block index is always the one of the current version of the
 * chapter, the one the reader shows: the server realigns the anchors after a new ingestion. [myReactions] lists the
 * emojis the user added to the block, computed by the server from the token.
 */
@Serializable
data class BlockActivityDto(
    val blockIndex: Int = NO_BLOCK_INDEX,
    val commentCount: Long = 0,
    val reactions: List<EmojiTallyDto> = emptyList(),
    val myReactions: List<String> = emptyList(),
)

/**
 * The activity of a whole chapter. [orphanedComments] counts the comments whose passage left the chapter: they are
 * attached nowhere rather than to the wrong paragraph.
 */
@Serializable
data class ChapterActivityDto(
    val blocks: List<BlockActivityDto> = emptyList(),
    val orphanedComments: Long = 0,
)

/** A comment on a passage. Only a root comment has [replies]: a thread is never deeper than one level. */
@Serializable
data class PassageCommentDto(
    val id: Long,
    val userId: Long? = null,
    val pseudo: String? = null,
    val avatarUrl: String? = null,
    val body: String = "",
    val spoiler: Boolean = false,
    val mine: Boolean = false,
    val createdAt: String? = null,
    val mentions: List<MentionDto> = emptyList(),
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
    val reactions: List<EmojiTallyDto> = emptyList(),
    val myReactions: List<String> = emptyList(),
    val likes: Long = 0,
    val dislikes: Long = 0,
    /** 1 for a thumb up, -1 for a thumb down, 0 when the user has not voted. */
    val myVote: Int = 0,
    val replies: List<PassageCommentDto> = emptyList(),
)

/**
 * [spoiler] has no default on purpose: kotlinx.serialization leaves out of the JSON a field at its default value, and
 * the server would receive no `spoiler` at all. A null [parentId] opens a thread.
 */
@Serializable
data class CreatePassageCommentRequestDto(
    val blockIndex: Int,
    val body: String,
    val spoiler: Boolean,
    val parentId: Long? = null,
    val mentionedUserIds: List<Long> = emptyList(),
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
)

/** Adds, replaces or removes the reaction in one call, the reader's single gesture: the server decides which. */
@Serializable
data class ReactToPassageRequestDto(
    val blockIndex: Int,
    val emoji: String,
)

/** The reactions of a block after a gesture, enough to refresh it without asking again for the whole chapter. */
@Serializable
data class PassageReactionDto(
    val blockIndex: Int = NO_BLOCK_INDEX,
    val myReactions: List<String> = emptyList(),
    val reactions: List<EmojiTallyDto> = emptyList(),
)
