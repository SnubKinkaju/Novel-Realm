package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.GifPageResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.PageResponseChapterCommentResponse

private const val NO_DATE = ""

/** A comment with its fields at rest, which a test completes with `copy`. */
fun chapterComment(id: Long, body: String? = null): ChapterCommentResponse = ChapterCommentResponse(
    avatarUrl = null,
    body = body,
    createdAt = NO_DATE,
    deleted = false,
    dislikes = 0,
    edited = false,
    gifPreviewUrl = null,
    gifUrl = null,
    id = id,
    likes = 0,
    mentions = emptyList(),
    mine = false,
    myReactions = emptyList(),
    myVote = 0,
    pseudo = null,
    reactions = emptyList(),
    replies = emptyList(),
    updatedAt = NO_DATE,
    userId = null,
)

/** One page of threads; [totalPages] says whether more follow. */
fun chapterCommentPage(
    content: List<ChapterCommentResponse>,
    page: Int = 0,
    totalPages: Int = 1,
): PageResponseChapterCommentResponse = PageResponseChapterCommentResponse(
    content = content,
    page = page,
    propertySize = content.size,
    totalElements = content.size.toLong(),
    totalPages = totalPages,
)

fun gif(id: String, url: String = ""): GifResponse =
    GifResponse(height = 0, id = id, previewUrl = "", url = url, width = 0)

/** A page of GIFs; an empty [next] cursor marks the last one. */
fun gifPage(results: List<GifResponse>, next: String = ""): GifPageResponse =
    GifPageResponse(next = next, results = results)
