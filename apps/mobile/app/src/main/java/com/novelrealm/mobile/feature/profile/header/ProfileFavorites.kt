package com.novelrealm.mobile.feature.profile.header

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Radius
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.overview.ProfileUiState
import com.novelrealm.mobile.feature.profile.showcase.MAX_SHOWCASE
import com.novelrealm.mobile.feature.profile.showcase.ShowcaseRoute

private val SLOT_MAX_WIDTH = NrSocialGeometry.favoriteCoverLimit
private val HEADING_TRACKING = 0.12.em
private const val DASH = 12f

/**
 * The novels a member chose, as Letterboxd shows four favourite films: a titled shelf of large covers, each with its
 * title and its author. The owner fills the free places and edits the choice from the shelf's pencil.
 */
@Composable
internal fun ProfileFavorites(state: ProfileUiState, navigation: ProfileNavigation) {
    val locale = LocalConfiguration.current.locales[0]
    val profile = state.profile ?: return
    val owner = profile.audience == MemberAudience.OWNER && !state.preview

    if (profile.showcase.isEmpty() && !owner) return

    val choose = { navigation.onOpen(ShowcaseRoute(profile.member.id)) }
    Column(Modifier.fillMaxWidth().padding(start = NrSpace.lg, top = NrSpace.xl, end = NrSpace.lg)) {
        ShelfHeading(choose.takeIf { owner && profile.showcase.isNotEmpty() }, locale)

        if (profile.showcase.isEmpty()) {
            EmptyShelf(choose, Modifier.padding(top = NrSpace.sm))

            return@Column
        }

        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = NrSpace.sm)) {
            val width = ((maxWidth - NrSpace.md * (MAX_SHOWCASE - 1)) / MAX_SHOWCASE).coerceAtMost(SLOT_MAX_WIDTH)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(NrSpace.md, Alignment.CenterHorizontally)) {
                profile.showcase.forEach { novel ->
                    val book = CommunityNovel(novel.id, novel.novelRef)

                    FeaturedNovel(novel, { navigation.onNovel(book) }, Modifier.width(width))
                }

                if (owner) repeat(MAX_SHOWCASE - profile.showcase.size) { FreeSlot(choose, Modifier.width(width)) }
            }
        }
    }
}

@Composable
private fun ShelfHeading(edit: (() -> Unit)?, locale: java.util.Locale) {
    Row(Modifier.fillMaxWidth().heightIn(min = NrSize.touch), verticalAlignment = Alignment.CenterVertically) {
        NrText(NrTextRole.Inherit, stringResource(R.string.profile_favorite_novels_title).uppercase(locale),
            Modifier.weight(1f).semantics { heading() }, NrTextOptions(
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = HEADING_TRACKING),
                color = MaterialTheme.colorScheme.onSurfaceVariant))

        edit?.let { NrIconButton(NrIconButtonSpec(stringResource(R.string.profile_choose_favorites_description),
            Icons.Outlined.Edit), it) }
    }
}

@Composable
private fun FeaturedNovel(novel: ShowcaseNovelResponse, open: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(NrShape.small).clickable(role = Role.Button, onClick = open)
        .semantics(mergeDescendants = true) {}) {
        NovelCover(novel.coverImageUrl, null, Modifier.fillMaxWidth().shadow(NrElevation.menu, NrShape.small),
            CoverFrame(shape = NrShape.small, fallbackTitle = novel.title, artworkKey = novel.title))
        NrText(NrTextRole.Item, novel.title, Modifier.padding(top = NrSpace.sm),
            NrTextOptions(minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis))
        NrText(NrTextRole.Caption, novel.author,
            options = NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis))
    }
}

/** The owner's shelf before any choice: one dashed invitation rather than three empty places. */
@Composable
private fun EmptyShelf(choose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(NrShape.medium).dashed(colors.outline, Radius.medium)
        .clickable(role = Role.Button, onClick = choose).padding(NrSpace.lg),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrIcon(NrIconSpec(Icons.Outlined.Add, null))
        Column(Modifier.weight(1f)) {
            NrText(NrTextRole.Item, stringResource(R.string.profile_favorites_empty_title))
            NrText(NrTextRole.Detail,
                pluralStringResource(R.plurals.profile_favorites_maximum_help, MAX_SHOWCASE, MAX_SHOWCASE),
                options = NrTextOptions(color = colors.onSurfaceVariant))
        }
    }
}

@Composable
private fun FreeSlot(choose: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(NrLayout.coverRatio).clip(NrShape.small)
        .dashed(MaterialTheme.colorScheme.outline, Radius.small)
        .clickable(role = Role.Button, onClick = choose), contentAlignment = Alignment.Center) {
        NrIcon(NrIconSpec(Icons.Outlined.Add, stringResource(R.string.profile_add_favorite_description)))
    }
}

private fun Modifier.dashed(color: Color, radius: Dp): Modifier = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(radius.toPx()), style = Stroke(NrLayout.hairline.toPx() * 2,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH))))
}
