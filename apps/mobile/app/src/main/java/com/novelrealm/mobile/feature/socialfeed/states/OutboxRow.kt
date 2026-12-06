package com.novelrealm.mobile.feature.socialfeed.states

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.novelrealm.mobile.core.data.composer.OutboxState
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import java.io.File

/**
 * The post on its way, on top of the tab: its first image and a bar that fills as the images leave, then
 * « Réessayer » when it failed; a tap on a failed post opens it again in the composer.
 */
@Composable
fun OutboxRow(outbox: OutboxState, commands: OutboxCommands, modifier: Modifier = Modifier) {
    when (outbox) {
        is OutboxState.Sending -> Column(modifier.fillMaxWidth()) {
            val progress = outbox.progress

            if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())

            val label = progress?.let { "Envoi de votre publication · ${(it * PERCENT).toInt()} %" }
            OutboxLine(outbox.draft, label ?: "Envoi de votre publication…")
        }
        is OutboxState.Failed -> Row(modifier.clickable(onClickLabel = "Modifier la publication",
            onClick = commands.edit), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { OutboxLine(outbox.draft, "Échec de l’envoi · ${outbox.message}") }
            NrIconButton(NrIconButtonSpec("Réessayer", Icons.Outlined.Refresh), commands.retry)
            NrIconButton(NrIconButtonSpec("Abandonner la publication", Icons.Outlined.Close), commands.abandon)
        }
        else -> Unit
    }
}

/** What the row of the post on its way leads to: sending it again, giving it up, or opening it in the composer. */
data class OutboxCommands(val retry: () -> Unit, val abandon: () -> Unit, val edit: () -> Unit)

@Composable
private fun OutboxLine(draft: PostDraft, label: String) {
    val image = draft.images.firstOrNull()

    Row(Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        if (image != null) {
            AsyncImage(File(image.path), null, Modifier.size(NrSize.iconState).clip(NrShape.small),
                contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(NrSize.iconMeta),
                tint = materialAppearance().colors.inkMuted)
        }

        NrText(NrTextRole.Secondary, label)
    }
}

private const val PERCENT = 100
