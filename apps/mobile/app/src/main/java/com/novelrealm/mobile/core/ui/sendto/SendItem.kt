package com.novelrealm.mobile.core.ui.sendto

import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MessagePostResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.ui.avatar.identity
import kotlinx.serialization.Serializable

/** What « Envoyer en message » sends: a novel, a chapter or a quote as its card, or a post of the Fil. */
@Serializable
internal sealed interface SendItem {
    @Serializable
    data class Share(val card: MessageShareResponse) : SendItem

    @Serializable
    data class Post(val post: MessagePostResponse) : SendItem

    companion object {
        /** A post as its bubble will show it, read from what the Fil already holds. */
        fun post(post: SocialPostResponse): SendItem = Post(MessagePostResponse(
            postId = post.id,
            available = true,
            author = post.author.identity.let {
                DirectMemberResponse(id = post.author.id, pseudo = it.pseudo.orEmpty(),
                    avatarUrl = it.avatarUrl, deleted = it.deleted)
            },
            excerpt = post.excerpt(),
            thumbnailUrl = post.content?.media?.firstOrNull()?.url ?: post.content?.card?.photoUrl,
            bookTitle = post.book?.title,
            spoilerHidden = post.spoilerHidden,
            spoiler = post.spoiler,
        ))
    }
}

/** The author's words, else the quote between guillemets, else the review, on one line, as the server cuts them. */
private fun SocialPostResponse.excerpt(): String? {
    val words = content?.text?.takeIf { it.isNotBlank() } ?: content?.quotedText?.let { "« ${it.trim()} »" }
        ?: content?.reviewText

    return words?.replace(Blanks, " ")?.trim()?.takeIf { it.isNotEmpty() }
}

private val Blanks = Regex("\\s+")
