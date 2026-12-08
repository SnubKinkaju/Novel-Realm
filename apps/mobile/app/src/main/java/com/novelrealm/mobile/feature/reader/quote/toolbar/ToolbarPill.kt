package com.novelrealm.mobile.feature.reader.quote.toolbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.feature.reader.quote.selection.MAX_QUOTE_LENGTH
import com.novelrealm.mobile.feature.reader.quote.surface.QuoteSurface

internal sealed interface ToolbarAction {
    val label: String
    val icon: ImageVector

    fun iconButton(status: NrButtonStatus = NrButtonStatus.Ready) = NrIconButtonSpec(label, icon, state = status)

    fun textButton(status: NrButtonStatus = NrButtonStatus.Ready) = NrButtonSpec(label, NrButtonKind.Text, status, icon)

    data object Cite : ToolbarAction {
        override val label = "Citer"
        override val icon = Icons.Rounded.FormatQuote
    }

    data object Copy : ToolbarAction {
        override val label = "Copier"
        override val icon = Icons.Outlined.ContentCopy
    }

    data object Comment : ToolbarAction {
        override val label = "Commenter"
        override val icon = Icons.Outlined.ChatBubbleOutline
    }
}

internal class ToolbarActions(
    val citeStatus: NrButtonStatus,
    val onCite: () -> Unit,
    val onCopy: () -> Unit,
    val onComment: (() -> Unit)?,
    val onCard: (() -> Unit)?,
    val cardStatus: NrButtonStatus = NrButtonStatus.Ready,
)

internal data class ToolbarNotice(val text: String, val count: String?)

internal fun toolbarNotice(error: String?, length: Int): ToolbarNotice? = when {
    error != null -> ToolbarNotice(error, count = null)
    length > MAX_QUOTE_LENGTH -> ToolbarNotice("Trop long pour une citation", "$length / $MAX_QUOTE_LENGTH")
    else -> null
}

@Composable
internal fun ToolbarPill(actions: ToolbarActions, notice: ToolbarNotice?, compact: Boolean, owner: NrAppearance =
    materialAppearance()) {
    QuoteSurface {
        Column(Modifier.width(IntrinsicSize.Max)) {
            Row(Modifier.padding(NrSpace.xs), verticalAlignment = Alignment.CenterVertically) {
                if (compact) {
                    NrIconButton(ToolbarAction.Cite.iconButton(actions.citeStatus), actions.onCite, owner = owner)
                } else {
                    NrButton(ToolbarAction.Cite.textButton(actions.citeStatus), actions.onCite, owner = owner)
                }

                NrIconButton(ToolbarAction.Copy.iconButton(), actions.onCopy, owner = owner)
                actions.onComment?.let { NrIconButton(ToolbarAction.Comment.iconButton(), it, owner = owner) }
                actions.onCard?.let { create ->
                    NrIconButton(NrIconButtonSpec("Créer une carte", Icons.Outlined.Style, state = actions.cardStatus),
                        create, owner = owner)
                }
            }

            notice?.let {
                NrDivider()
                Column(Modifier.fillMaxWidth().padding(NrSpace.md).semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                }, verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
                    NrText(NrTextRole.Secondary, it.text)
                    it.count?.let { count -> NrText(NrTextRole.Meta, count) }
                }
            }
        }
    }
}
