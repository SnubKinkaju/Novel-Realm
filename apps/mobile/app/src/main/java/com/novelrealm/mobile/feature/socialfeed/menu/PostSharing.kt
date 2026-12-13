package com.novelrealm.mobile.feature.socialfeed.menu

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedNavigation
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Sends a post out of the app: a card or images through the system share sheet at full size, as the viewer does, words
 * as text signed by their author; or saves its card or images in the phone’s gallery. [feedback] tells how it went.
 */
internal class PostSharing(
    private val context: Context,
    private val scope: CoroutineScope,
    private val navigation: FeedNavigation,
    private val feedback: PostSharingFeedback,
) {
    fun share(post: SocialPostResponse) {
        if (!post.downloadable) return open(textIntent(post))

        scope.launch {
            navigation.share(post)?.let(::open) ?: feedback.say(UiText.Resource(R.string.feed_share_failed_message))
        }
    }

    fun save(post: SocialPostResponse) {
        scope.launch {
            if (navigation.save(post)) {
                feedback.haptics.confirm()

                val message = if (post.content?.media.orEmpty().size > 1) {
                    R.string.feed_images_saved_message
                } else {
                    R.string.feed_image_saved_message
                }

                feedback.say(UiText.Resource(message))
            } else {
                feedback.say(UiText.Resource(R.string.feed_save_image_failed_message))
            }
        }
    }

    private fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            feedback.say(UiText.Resource(R.string.feed_no_share_target_message))
        }
    }

    private fun textIntent(post: SocialPostResponse): Intent {
        val words = post.content?.let { it.text ?: it.reviewText }.orEmpty()
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, UiText.Resource(R.string.feed_share_post_text,
                listOf(words, post.author.pseudo)).resolve(context))

        return Intent.createChooser(send, null)
    }
}

/** How a share or a download tells the member it went: a notice, and a confirming tick when saved. */
internal data class PostSharingFeedback(val haptics: NrHaptics, val say: (UiText) -> Unit)

@Composable
internal fun rememberPostSharing(navigation: FeedNavigation, say: (UiText) -> Unit): PostSharing {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberNrHaptics()
    val current = rememberUpdatedState(say)

    return remember(context, scope, navigation, haptics) {
        PostSharing(context, scope, navigation, PostSharingFeedback(haptics) { current.value(it) })
    }
}
