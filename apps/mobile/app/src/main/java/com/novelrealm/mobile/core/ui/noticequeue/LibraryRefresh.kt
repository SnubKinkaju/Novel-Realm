package com.novelrealm.mobile.core.ui.noticequeue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RefreshFeedback(val notice: NrNotice? = null, val pulling: Boolean = false)

/** Only the screen that requested the update acknowledges it. The worker reports progress through Android. */
internal class LibraryRefresh(private val scope: CoroutineScope, private val request: suspend (Long?) -> Boolean) {
    private val feedback = MutableStateFlow(RefreshFeedback())
    val state = feedback.asStateFlow()

    fun start(categoryId: Long?, fromPull: Boolean) {
        scope.launch {
            val started = request(categoryId)
            val message = when {
                !started -> R.string.library_update_running_message
                categoryId != null -> R.string.library_updating_category_message
                else -> R.string.library_updating_library_message
            }

            val notice = NrNotice(UUID.randomUUID().toString(), UiText.Resource(message))
            val pulling = started && fromPull

            feedback.value = RefreshFeedback(notice, pulling)

            if (pulling) {
                delay(1.seconds)
                feedback.update { if (it.notice == notice) it.copy(pulling = false) else it }
            }
        }
    }

    fun dismiss(id: String) {
        feedback.update { if (it.notice?.id == id) RefreshFeedback() else it }
    }
}

/** A short status belongs to the current visit. Returning to the tab must not replay it. */
@Composable
internal fun RefreshNoticeEffect(feedback: RefreshFeedback, onEnd: (String) -> Unit) {
    val latest by rememberUpdatedState(feedback.notice)
    val end by rememberUpdatedState(onEnd)

    DisposableEffect(Unit) {
        onDispose { latest?.let { end(it.id) } }
    }
}
