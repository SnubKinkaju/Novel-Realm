package com.novelrealm.mobile.core.designsystem.notice

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCallbacks
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeInput
import com.novelrealm.mobile.core.designsystem.gesture.swipeThreshold
import com.novelrealm.mobile.core.designsystem.gesture.watchSwipe
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.resolve
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun NrSnackbarHost(queue: NrNoticeQueue, modifier: Modifier = Modifier, motion: NrMotion = platformMotion()) {
    var completed by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val onResult by rememberUpdatedState(queue.onResult)
    SideEffect {
        val retained = completed.filter { id -> queue.pending.any { it.id == id } }

        if (retained.size != completed.size) completed = retained
    }

    val notice = queue.next(completed) ?: return

    key(notice.id) {
        val finish: (NrNoticeResult) -> Unit = { result ->
            if (notice.id !in completed) {
                completed = completed + notice.id
                onResult(notice.id, result)
            }
        }

        val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
            notice.durationMillis, containsIcons = false, containsText = true,
            containsControls = notice.actionLabel != null,
        ) ?: notice.durationMillis

        val started = rememberSaveable { SystemClock.elapsedRealtime() }

        LaunchedEffect(timeout) {
            if (timeout != Long.MAX_VALUE) {
                delay((timeout - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
                finish(NrNoticeResult.Expired)
            }
        }

        NoticeBar(notice, finish, motion, modifier)
    }
}

@Composable
private fun NoticeBar(notice: NrNotice, finish: (NrNoticeResult) -> Unit, motion: NrMotion, modifier: Modifier =
    Modifier) {
    val progress = remember { Animatable(if (motion == NrMotion.Instant) 1f else 0f) }

    LaunchedEffect(motion) { progress.animateTo(1f, motion.effect()) }

    val floating = modifier.widthIn(max = NrLayout.sheetWidth).fillMaxWidth()
        .padding(start = NrSpace.sm, end = NrSpace.sm, bottom = NrSpace.sm)
        .dismissibleNotice(motion) { finish(NrNoticeResult.Dismissed) }.graphicsLayer {
            alpha = progress.value
            translationY = if (motion == NrMotion.Full) NrSpace.sm.toPx() * (1f - progress.value) else 0f
        }

    NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, NrShape.medium, NrElevation.menu), floating) {
        val end = if (notice.actionLabel == null) NrSpace.lg else NrSpace.xs
        Row(Modifier.fillMaxWidth().heightIn(min = NrSize.touch).padding(start = NrSpace.lg, end = end),
            horizontalArrangement = Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(notice.message.resolve(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                maxLines = notice.messageLines, overflow = TextOverflow.Ellipsis)
            notice.actionLabel?.let { NoticeAction(it.resolve()) { finish(NrNoticeResult.Performed) } }
        }
    }
}

@Composable
private fun NoticeAction(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(NrShape.medium).clickable(role = Role.Button, onClick = onClick)
        .sizeIn(minWidth = NrSize.touch, minHeight = NrSize.touch).padding(horizontal = NrSpace.md),
        contentAlignment = Alignment.Center) {
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Modifier.dismissibleNotice(motion: NrMotion, onDismiss: () -> Unit): Modifier {
    val dismissLabel = stringResource(R.string.kit_snackbar_dismiss_description)

    val finish by rememberUpdatedState(onDismiss)
    var distance by remember { mutableFloatStateOf(0f) }
    val offset by animateFloatAsState(distance, if (distance == 0f) motion.controlSpring() else snap(),
        label = "notice swipe")

    return semantics {
        liveRegion = LiveRegionMode.Polite
        dismiss(dismissLabel) { finish(); true }
    }.pointerInput(Unit) {
        watchSwipe(NrSwipeInput(1f, 0, 0) { true }, NrSwipeCallbacks(
            onMove = { distance = it },
            onRelease = {
                val threshold = swipeThreshold(size.width.toFloat(), NrSize.twoLineRow.toPx())

                if (abs(distance) >= threshold) finish()
            },
            onCancel = { distance = 0f },
        ))
    }.graphicsLayer { translationX = offset }
}
