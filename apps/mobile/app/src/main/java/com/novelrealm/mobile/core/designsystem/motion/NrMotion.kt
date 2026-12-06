package com.novelrealm.mobile.core.designsystem.motion

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Curve
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

private const val CONTROL_DAMPING = 0.90f
private const val CONTROL_STIFFNESS = 700f

private const val SHEET_DAMPING = 1f
private const val SHEET_STIFFNESS = 400f

private const val SELECTION_DAMPING = 0.85f
private const val SELECTION_STIFFNESS = 500f

enum class NrMotion {
    Full, Reduced, Instant;

    fun <T> effect(duration: Int = Duration.normal): FiniteAnimationSpec<T> = when (this) {
        Full -> tween(duration, easing = Curve.standard)
        Reduced -> tween(Duration.fast, easing = Curve.standard)
        Instant -> snap()
    }

    fun <T> controlSpring(): AnimationSpec<T> = spatial(CONTROL_DAMPING, CONTROL_STIFFNESS)

    fun <T> sheetSpring(): AnimationSpec<T> = spatial(SHEET_DAMPING, SHEET_STIFFNESS)

    fun <T> selectionSpring(): AnimationSpec<T> = spatial(SELECTION_DAMPING, SELECTION_STIFFNESS)

    private fun <T> spatial(damping: Float, stiffness: Float): AnimationSpec<T> =
        if (this == Full) spring(dampingRatio = damping, stiffness = stiffness) else snap()

    companion object {
        fun fromScale(scale: Float): NrMotion = when {
            scale <= 0f -> Instant
            scale < 1f -> Reduced
            else -> Full
        }
    }
}

@Composable
internal fun systemMotion(): NrMotion {
    val resolver = LocalContext.current.contentResolver
    val setting = Settings.Global.ANIMATOR_DURATION_SCALE

    fun readScale() = Settings.Global.getFloat(resolver, setting, 1f)

    var scale by remember(resolver) { mutableFloatStateOf(readScale()) }

    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scale = readScale()
            }
        }

        resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
        scale = readScale()
        onDispose { resolver.unregisterContentObserver(observer) }
    }

    return NrMotion.fromScale(scale)
}

@Composable
internal fun platformMotion(): NrMotion {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f

    return NrMotion.fromScale(scale)
}
