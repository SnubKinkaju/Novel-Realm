package com.novelrealm.mobile.core.designsystem.notice

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.novelrealm.mobile.core.designsystem.text.resolve

/** Delivers passive messages once the screen resumes. Actionable notices belong to [NrSnackbarHost]. */
@Composable
fun NrToast(notices: List<NrNotice>, onShow: (String) -> Unit) {
    val notice = notices.firstOrNull() ?: return
    val message = notice.message.resolve()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val shown by rememberUpdatedState(onShow)

    LaunchedEffect(lifecycle, notice.id, message) {
        lifecycle.withResumed {
            context.showNrToast(message)
            shown(notice.id)
        }
    }
}

/** A direct response to a gesture or a page closing, when the screen has no pending message to consume. */
fun Context.showNrToast(message: String, long: Boolean = false) {
    Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}
