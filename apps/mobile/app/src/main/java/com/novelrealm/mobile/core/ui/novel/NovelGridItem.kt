// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.badge.display
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Immutable
data class NovelGridCard(val title: String, val coverUrl: String?, val author: String? = null,
    val statusLabel: String? = null, val unreadCount: Long = 0, val readFraction: Float? = null,
    val inLibrary: Boolean = false)

data class NovelGridActions(val onClick: () -> Unit, val onLongClick: (() -> Unit)? = null,
    val onToggleLibrary: (() -> Unit)? = null, val clickLabel: String? = null,
    val longClickLabel: String? = null)

enum class NrNovelLayout { Grid, Dense, List }

data class NrNovelCardSpec(val book: NovelGridCard, val layout: NrNovelLayout = NrNovelLayout.Grid,
    val selected: Boolean? = null, val artworkKey: String = book.title)

@Composable
fun NrNovelCard(card: NrNovelCardSpec, actions: NovelGridActions, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    if (card.layout == NrNovelLayout.List) {
        owner.NovelListCard(card, actions, modifier)

        return
    }

    val book = card.book
    val open = actions.clickLabel ?: stringResource(R.string.common_open)
    val select = actions.longClickLabel ?: stringResource(R.string.common_select)
    val target = modifier.semantics {
        onClick(label = open, action = null)

        if (actions.onLongClick != null) onLongClick(label = select, action = null)
    }
    val cover: @Composable BoxScope.() -> Unit = {
        NovelArtwork(book.coverUrl, null, Modifier.fillMaxSize(), CoverFrame(shape =
            MaterialTheme.shapes.extraSmall,
            artworkKey = card.artworkKey))

        if (card.selected == null) {
            LibraryHeart(book.inLibrary, actions.onToggleLibrary, Modifier.align(Alignment.TopEnd), owner = owner)
        }
    }
    val unread: @Composable RowScope.() -> Unit = { NovelUnreadBadge(book.unreadCount) }
    if (card.layout == NrNovelLayout.Dense) {
        CompactGridItem(GridArtwork(cover = cover, title = book.title, badges = CoverBadges(unread)),
            GridSelection(card.selected == true, actions.onClick, actions.onLongClick),
            target)
    } else {
        ComfortableGridItem(GridArtwork(cover = cover, title = book.title, badges = CoverBadges(unread)),
            GridSelection(card.selected == true, actions.onClick, actions.onLongClick),
            target)
    }
}

@Composable
private fun NrAppearance.NovelListCard(card: NrNovelCardSpec, actions: NovelGridActions, modifier: Modifier =
    Modifier) {
    val appearance = this

    val book = card.book
    val target = modifier.semantics { card.selected?.let { selected = it } }
        .nrPress(NrPressActions(actions.clickLabel ?: stringResource(R.string.common_open), actions.onClick,
            actions.longClickLabel ?: stringResource(R.string.common_select), actions.onLongClick))
    Row(target.fillMaxWidth().padding(vertical = NrSpace.sm), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        appearance.CardJacket(card, Modifier.width(NrSize.row))
        appearance.CardCaption(card, Modifier.weight(1f))

        if (card.selected == null) {
            CoverCount(book.unreadCount, owner = appearance)
            LibraryHeart(book.inLibrary, actions.onToggleLibrary, owner = appearance)
        }
    }

}

@Composable
private fun NovelUnreadBadge(count: Long) {
    val badge = unreadBadge(count, unreadDescription(count).resolve())
    val text = badge.display() ?: return

    Badge(text, Modifier.semantics { contentDescription = badge.description })
}

@Composable
private fun NrAppearance.CardJacket(card: NrNovelCardSpec, modifier: Modifier = Modifier) {
    val appearance = this

    val colors = appearance.colors
    val scheme = MaterialTheme.colorScheme
    Box(modifier.clip(NrShape.medium)) {
        NovelCover(card.book.coverUrl, null, Modifier.fillMaxWidth(),
            CoverFrame(artworkKey = card.artworkKey))
        if (card.selected == true) {
            Box(Modifier.matchParentSize().background(colors.overlay).border(NrLayout.focusStroke,
                scheme.primary, NrShape.medium))
        }

        if (card.selected == true) CoverSelection(Modifier.align(Alignment.TopStart).padding(NrSpace.xs), owner =
            appearance)

        if (card.selected == null) {
            ReadingProgressBar(card.book.readFraction, Modifier.align(Alignment.BottomStart), owner = appearance)
        }
    }
}

@Composable
private fun NrAppearance.CardCaption(card: NrNovelCardSpec, modifier: Modifier = Modifier) {
    val appearance = this

    val book = card.book
    val colors = appearance.colors
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
        val lines = if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.8f) Int.MAX_VALUE else 2
        NrText(NrTextRole.Item, book.title,
            options = NrTextOptions(color = scheme.onSurface, maxLines = lines, overflow = TextOverflow.Ellipsis))

        book.author?.let { NrText(NrTextRole.Secondary, it,
            options = NrTextOptions(color = colors.inkMuted, maxLines = lines, overflow = TextOverflow.Ellipsis)) }
        book.statusLabel?.let { NrBadge(NrBadgeSpec.Status(it), owner = appearance) }
    }
}
