package com.novelrealm.mobile.feature.quote.gallery.chrome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.editor.NrDestination
import com.novelrealm.mobile.core.designsystem.editor.NrDestinationSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.core.ui.novel.chapterLine
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryAction
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryCommand
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryItem
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryUiState

/**
 * Close, what the item shown is, the post of a profile's card, and where the item stands among the others. A card
 * names its novel and its chapter; an image its author, and its book or its date.
 */
@Composable
internal fun GalleryTopBar(state: GalleryUiState, onAction: (GalleryAction) -> Unit) {
    val item = state.current ?: return
    val (title, detail) = item.titles()

    Row(Modifier.fillMaxSize().padding(horizontal = NrSpace.xs), Arrangement.spacedBy(NrSpace.xs),
        Alignment.CenterVertically) {
        NrIconButton(NrIconButtonSpec("Fermer", Icons.Outlined.Close), { onAction(GalleryAction.Close) })
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            CompositionLocalProvider(LocalContentColor provides materialAppearance().colors.inkMuted) {
                Text(detail, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }

        if (GalleryCommand.POST in state.commands) {
            NrDestination(NrDestinationSpec("Publication", Icons.AutoMirrored.Outlined.OpenInNew, compact = true),
                { onAction(GalleryAction.Run(GalleryCommand.POST)) })
        }

        if (state.items.size > 1) {
            NrText(NrTextRole.Meta, "${state.index + 1} / ${state.items.size}", Modifier.padding(end = NrSpace.md))
        }
    }
}

/**
 * What anyone can do with the item shown, and what its author can: at most five, spread across the row. Only a quote
 * its owner still has goes in a message, as the server allows.
 */
@Composable
internal fun GalleryActions(state: GalleryUiState, onAction: (GalleryAction) -> Unit) {
    Row(Modifier.fillMaxSize().padding(horizontal = NrSpace.lg), Arrangement.SpaceEvenly,
        Alignment.CenterVertically) {
        state.commands.filter { it != GalleryCommand.POST }.forEach { command ->
            NrDestination(destination(command, state.busy), { onAction(GalleryAction.Run(command)) })
        }
    }
}

private fun destination(command: GalleryCommand, busy: GalleryCommand?): NrDestinationSpec = when (command) {
    GalleryCommand.SHARE -> NrDestinationSpec("Partager", Icons.Outlined.Share, busy = busy == command)
    GalleryCommand.SEND -> NrDestinationSpec("Envoyer", Icons.AutoMirrored.Outlined.Send)
    GalleryCommand.SAVE -> NrDestinationSpec("Télécharger", Icons.Outlined.Download, busy = busy == command)
    GalleryCommand.NOVEL -> NrDestinationSpec("Voir le roman", Icons.AutoMirrored.Outlined.MenuBook)
    GalleryCommand.EDIT, GalleryCommand.POST -> NrDestinationSpec("Modifier", Icons.Outlined.Edit)
}

private fun GalleryItem.titles(): Pair<String, String> = when (this) {
    is GalleryItem.Card -> passage.novel to chapterLine(passage.chapterTitle, passage.chapter)
    is GalleryItem.Image -> author to (bookLabel ?: relativeTimeLabel(publishedAt))
}
