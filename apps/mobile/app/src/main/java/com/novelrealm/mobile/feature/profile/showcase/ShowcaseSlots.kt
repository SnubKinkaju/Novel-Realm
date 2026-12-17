package com.novelrealm.mobile.feature.profile.showcase

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Radius
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

private val SLOT_WIDTH = NrSocialGeometry.showcaseCover
private val ROW_COVER_WIDTH = NrSocialGeometry.cover
private const val DASH = 10f

/**
 * The three places of the shelf, filled in the order of the profile, with the count and the limit said in words: a
 * tap on a cover gives its place back.
 */
@Composable
internal fun ShowcaseSlots(chosen: List<ShowcaseNovelResponse>, onRemove: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        SlotsHeader(chosen.size)

        Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            repeat(MAX_SHOWCASE) { place ->
                val novel = chosen.getOrNull(place)

                if (novel == null) FreePlace() else ChosenPlace(novel) { onRemove(novel.id) }
            }
        }
    }
}

/** The limit in words, and the count of the places taken, in the accent once the shelf is full. */
@Composable
private fun SlotsHeader(count: Int) {
    val colors = MaterialTheme.colorScheme
    val full = count >= MAX_SHOWCASE

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            NrText(NrTextRole.Item,
                pluralStringResource(R.plurals.profile_showcase_limit_title, MAX_SHOWCASE, MAX_SHOWCASE))
            NrText(NrTextRole.Detail, stringResource(R.string.profile_showcase_order_help),
                options = NrTextOptions(color = colors.onSurfaceVariant))
        }

        val role = if (full) NrSurfaceRole.Primary else NrSurfaceRole.Raised

        NrSurface(NrSurfaceSpec(role, NrShape.pill)) {
            NrText(NrTextRole.Label, "$count/$MAX_SHOWCASE",
                Modifier.padding(horizontal = NrSpace.md, vertical = NrSpace.xs),
                NrTextOptions(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun ChosenPlace(novel: ShowcaseNovelResponse, remove: () -> Unit) {
    val removeLabel = stringResource(R.string.profile_showcase_remove_description, novel.title)
    Box(Modifier.width(SLOT_WIDTH).clickable(role = Role.Button, onClickLabel = removeLabel,
        onClick = remove)) {
        NovelCover(novel.coverImageUrl, novel.title, Modifier.fillMaxWidth(), CoverFrame(shape = NrShape.small,
            fallbackTitle = novel.title, artworkKey = novel.title))
        NrSurface(NrSurfaceSpec(NrSurfaceRole.Inverse, NrShape.circle),
            Modifier.align(Alignment.TopEnd).offset(x = NrSpace.xs, y = -NrSpace.xs).size(NrSize.iconInline)) {
            NrIcon(NrIconSpec(Icons.Outlined.Close, null), Modifier.padding(NrSpace.hair))
        }
    }
}

@Composable
private fun FreePlace() {
    val outline = MaterialTheme.colorScheme.outline
    Box(Modifier.width(SLOT_WIDTH).aspectRatio(NrLayout.coverRatio).drawBehind {
        drawRoundRect(outline, cornerRadius = CornerRadius(Radius.small.toPx()), style = Stroke(
            NrLayout.hairline.toPx() * 2, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH))))
    })
}

/** How a novel of the list reads: chosen, free to choose, or held back because the shelf is full. */
internal data class ShowcaseChoice(val novel: ShowcaseNovelResponse, val chosen: Boolean, val blocked: Boolean)

/**
 * A novel of the library with its cover. Once the shelf is full the others dim but still answer a tap, with the offer
 * to replace a chosen one, rather than doing nothing.
 */
@Composable
internal fun ShowcaseChoiceRow(choice: ShowcaseChoice, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val novel = choice.novel

    val dim = if (choice.blocked) ContentAlpha.DISABLED else 1f
    val blockedDescription = pluralStringResource(R.plurals.profile_showcase_limit_reached, MAX_SHOWCASE, MAX_SHOWCASE)
    Row(Modifier.fillMaxWidth().heightIn(min = NrSize.twoLineRow).toggleable(choice.chosen, role = Role.Checkbox) {
        onToggle()
    }.semantics { if (choice.blocked) stateDescription = blockedDescription }
        .padding(horizontal = NrSpace.lg, vertical = NrSpace.sm).alpha(dim),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NovelCover(novel.coverImageUrl, null, Modifier.width(ROW_COVER_WIDTH).clip(NrShape.tiny),
            CoverFrame(shape = NrShape.tiny, fallbackTitle = novel.title, artworkKey = novel.title))
        Column(Modifier.weight(1f)) {
            NrText(NrTextRole.Body, novel.title,
                options = NrTextOptions(maxLines = 2, overflow = TextOverflow.Ellipsis))
            NrText(NrTextRole.Detail, novel.author,
                options = NrTextOptions(color = colors.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis))
        }

        val mark = if (choice.chosen) Icons.Filled.CheckCircle else Icons.Outlined.Circle
        NrIcon(NrIconSpec(mark, null), Modifier.size(NrSize.iconAction),
            tint = if (choice.chosen) colors.primary else colors.outline)
    }
}
