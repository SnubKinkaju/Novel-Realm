package com.novelrealm.mobile.app.navigation.profile

import com.novelrealm.mobile.app.navigation.inbox.readerRouteOf
import com.novelrealm.mobile.feature.profile.content.ProfileContentNavigation
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute

/**
 * The route a tab of the profile asks for through `ProfileTabNavigation.open`: a [ProfileContentNavigation] becomes the
 * route of the feature that shows it, and a route passes as it is.
 */
internal fun profileContentRoute(target: Any): Any = when (target) {
    is ProfileContentNavigation.Chapter -> ReaderRoute(target.novelId, target.chapterId)
    is ProfileContentNavigation.Comment ->
        readerRouteOf(target.chapter.novelId, target.chapter.chapterId, target.block, target.commentId)
    is ProfileContentNavigation.Publication -> PostRoute(target.postId)
    is ProfileContentNavigation.QuoteGallery ->
        GalleryRoute.cards(target.cards, target.index, target.ownerId, target.pseudo)
    is ProfileContentNavigation.Compose -> ComposerRoute.withCard(target.quoteId, target.passage)
    else -> target
}
