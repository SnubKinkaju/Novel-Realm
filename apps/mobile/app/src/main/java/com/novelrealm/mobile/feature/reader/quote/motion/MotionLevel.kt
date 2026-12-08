package com.novelrealm.mobile.feature.reader.quote.motion

import com.novelrealm.mobile.core.designsystem.motion.NrMotion

/** Android's Remove animations accessibility setting sets the animator duration scale to zero. */
internal enum class MotionLevel {
    NONE,

    REDUCED,

    FULL,
    ;

    val animated: Boolean get() = this != NONE

    val decorated: Boolean get() = this == FULL

    companion object {
        fun forAnimatorScale(scale: Float): MotionLevel = when {
            scale.isNaN() || scale >= 1f -> FULL
            scale <= 0f -> NONE
            else -> REDUCED
        }
    }
}

internal fun NrMotion.quoteMotionLevel(): MotionLevel = when (this) {
    NrMotion.Full -> MotionLevel.FULL
    NrMotion.Reduced -> MotionLevel.REDUCED
    NrMotion.Instant -> MotionLevel.NONE
}
