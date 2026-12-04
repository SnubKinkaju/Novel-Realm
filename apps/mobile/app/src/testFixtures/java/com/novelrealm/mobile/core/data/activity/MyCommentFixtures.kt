package com.novelrealm.mobile.core.data.activity

import com.novelrealm.client.model.Kind
import com.novelrealm.client.model.MyCommentResponse
import com.novelrealm.client.model.PageResponseMyCommentResponse

private const val NOVEL_ID = 1L
private const val CHAPTER_ID = 10L

/** A comment of the user, on the first chapter of a novel, which a test completes with `copy`. */
fun myComment(kind: Kind, id: Long): MyCommentResponse = MyCommentResponse(
    blockIndex = null,
    body = "",
    chapterId = CHAPTER_ID,
    chapterNumber = 1,
    chapterTitle = "",
    createdAt = "",
    gifPreviewUrl = null,
    gifUrl = null,
    id = id,
    kind = kind,
    novelCoverUrl = null,
    novelId = NOVEL_ID,
    novelTitle = "",
    passageExcerpt = null,
    reply = false,
    spoiler = false,
)

/** One page of the feed; [totalElements] counts the whole feed, and [totalPages] says whether more pages follow. */
fun myCommentPage(
    content: List<MyCommentResponse>,
    page: Int = 0,
    totalElements: Long = content.size.toLong(),
    totalPages: Int = 1,
): PageResponseMyCommentResponse = PageResponseMyCommentResponse(
    content = content,
    page = page,
    propertySize = content.size,
    totalElements = totalElements,
    totalPages = totalPages,
)
