package com.novelrealm.mobile.core.ui.discussion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.veil.NrSpoilerLine
import com.novelrealm.mobile.core.designsystem.veil.NrVeilReason

@Composable
fun SpoilerGuard(onReveal: (() -> Unit)?, modifier: Modifier = Modifier, reason: NrVeilReason = NrVeilReason.Marked,
    content: @Composable () -> Unit) = materialAppearance().SpoilerGuard(onReveal, modifier, reason, content)

/**
 * A spoiler in place of the message, the one line of the veil: « Spoiler · Afficher ». A tap on the line shows the
 * message, which fades in where the line was.
 */
@Composable
fun NrAppearance.SpoilerGuard(onReveal: (() -> Unit)?, modifier: Modifier = Modifier,
    reason: NrVeilReason = NrVeilReason.Marked, content: @Composable () -> Unit) {
    AnimatedContent(onReveal, modifier, transitionSpec = { fadeIn() togetherWith fadeOut() },
        contentKey = { it == null }, label = "spoiler") { reveal ->

        if (reveal == null) content() else NrSpoilerLine(reason, reveal)
    }
}
