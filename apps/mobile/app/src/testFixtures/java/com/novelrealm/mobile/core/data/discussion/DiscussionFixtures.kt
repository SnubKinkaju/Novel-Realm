package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.ConversationRole
import com.novelrealm.client.model.GifPageResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.client.model.PageResponseChapterCommentResponse
import com.novelrealm.mobile.testing.InMemorySharedPreferences

private const val NO_DATE = ""
private const val GIF_MEMBER = "id/1"

/** A comment with its fields at rest, which a test completes with `copy`. */
fun chapterComment(id: Long, body: String? = null): ChapterCommentResponse = ChapterCommentResponse(
    avatarUrl = null,
    body = body,
    createdAt = NO_DATE,
    deleted = false,
    dislikes = 0,
    edited = false,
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
    replies = emptyList(),
    updatedAt = NO_DATE,
    userId = null,
)

/** One page of threads; [totalPages] says whether more follow, and the first carries the [total] of the chapter. */
fun chapterCommentPage(
    content: List<ChapterCommentResponse>,
    page: Int = 0,
    totalPages: Int = 1,
    total: Long? = null,
): PageResponseChapterCommentResponse = PageResponseChapterCommentResponse(
    content = content,
    page = page,
    propertySize = content.size,
    total = total,
    totalElements = content.size.toLong(),
    totalPages = totalPages,
)

fun gif(id: String, url: String = ""): GifResponse =
    GifResponse(height = 0, id = id, previewUrl = "", url = url, width = 0)

/** A page of GIFs; an empty [next] cursor marks the last one. */
fun gifPage(results: List<GifResponse>, next: String = ""): GifPageResponse =
    GifPageResponse(next = next, results = results)

fun mentionSuggestion(id: Long, pseudo: String, role: ConversationRole? = null): MentionSuggestionResponse =
    MentionSuggestionResponse(avatarUrl = null, id = id, pseudo = pseudo, role = role)

/** The favourite GIFs of a signed-in member, kept by [api] and cached in memory, for the screens that show them. */
fun signedInGifFavorites(api: FakeGifFavoriteApi = FakeGifFavoriteApi()): GifFavoritesRepository {
    val store = GifFavoritesStore(InMemorySharedPreferences(), GIF_MEMBER)

    return GifFavoritesRepository(api.apply { member = GIF_MEMBER }, store) { GIF_MEMBER }
}
