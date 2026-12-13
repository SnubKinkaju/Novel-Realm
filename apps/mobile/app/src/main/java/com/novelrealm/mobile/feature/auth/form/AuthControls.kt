package com.novelrealm.mobile.feature.auth.form

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
internal fun AuthAction(mode: AuthFormMode, notice: AuthNotice?, primary: NrButtonStatus, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        AuthNoticeSlot(notice)
        NrButton(NrButtonSpec(stringResource(mode.submitLabel), state = primary), onClick,
            Modifier.fillMaxWidth().height(NrSize.field))
    }
}

@Composable
private fun AuthNoticeSlot(notice: AuthNotice?) {
    val motion = materialAppearance().motion

    AnimatedContent(notice, Modifier.fillMaxWidth(), label = "auth notice", transitionSpec = {
        (fadeIn(motion.effect()) togetherWith fadeOut(motion.effect())) using SizeTransform(clip = false) { _, _ ->
            motion.effect()
        }
    }) { shown ->
        if (shown != null) NoticeRow(shown, Modifier.padding(bottom = NrSpace.md))
    }
}

@Composable
private fun NoticeRow(notice: AuthNotice, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ink = if (notice.error) colors.error else colors.onSurfaceVariant
    val ground = if (notice.error) colors.errorContainer else colors.surfaceVariant

    Row(modifier.fillMaxWidth().background(ground, NrShape.medium).padding(NrSpace.md)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        val icon = if (notice.error) Icons.Outlined.ErrorOutline else Icons.Outlined.Info
        CompositionLocalProvider(LocalContentColor provides ink) {
            NrIcon(NrIconSpec(icon, size = NrSize.iconInline))
            NrText(NrTextRole.Secondary, notice.message)
        }
    }
}

@Composable
internal fun AuthSwitch(mode: AuthFormMode, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else Opacity.disabledInk
    val prompt = stringResource(mode.switchPrompt)
    val action = stringResource(mode.switchAction)
    val label = buildAnnotatedString {
        withStyle(SpanStyle(color = colors.onSurfaceVariant.copy(alpha = alpha))) {
            append(prompt)
        }

        append(' ')
        withStyle(SpanStyle(color = colors.primary.copy(alpha = alpha), fontWeight = FontWeight.SemiBold)) {
            append(action)
        }
    }

    TextButton(onClick, modifier.heightIn(min = NrSize.touch), enabled = enabled) {
        Text(label, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
