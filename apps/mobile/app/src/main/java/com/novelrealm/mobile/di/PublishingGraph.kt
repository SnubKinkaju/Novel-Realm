package com.novelrealm.mobile.di

import android.content.Context
import com.novelrealm.client.api.ComposerApi
import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.PostConversationApi
import com.novelrealm.client.api.PostModerationApi
import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.api.SocialMediaApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.DraftImageEncoder
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.composer.OutboxServers
import com.novelrealm.mobile.core.data.composer.PostOutboxRepository
import com.novelrealm.mobile.core.data.publication.FeedTabStore
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import retrofit2.Retrofit

/**
 * What the posts of the Fil need: the composer's server, its draft and images on the device, and the outbox that
 * sends a post in the scope of the application, so that leaving the composer never stops it. [cards] gives the server
 * the card of a quote before its post, so that the post shows the card on screen.
 */
class PublishingGraph internal constructor(
    context: Context,
    private val retrofit: Retrofit,
    socialFeed: SocialFeedApi,
    scope: CoroutineScope,
    sessions: SessionStore,
    private val cards: suspend (Long) -> Unit,
) {
    private val folder = File(context.filesDir, "composer")
    private val account = { sessions.userId()?.toString() }

    val publications by lazy {
        SocialPublicationRepository(socialFeed, retrofit.create(PostConversationApi::class.java),
            retrofit.create(SocialPublicationApi::class.java), retrofit.create(MemberSafetyApi::class.java),
            retrofit.create(PostModerationApi::class.java))
    }

    val repository by lazy {
        ComposerRepository(retrofit.create(ComposerApi::class.java), retrofit.create(SocialMediaApi::class.java),
            retrofit.create(ProfileApi::class.java), images)
    }

    val drafts by lazy { PostDraftStore(folder, account, "draft") }

    val images by lazy { DraftImageEncoder(context.applicationContext, File(folder, "images"), Dispatchers.IO) }

    val tabs by lazy { FeedTabStore(context.applicationContext) }

    val outbox by lazy {
        PostOutboxRepository(scope, PostDraftStore(folder, account, "outbox"),
            OutboxServers(repository, publications, cards), sessions.isAuthenticated).also(sessions::register)
    }
}
