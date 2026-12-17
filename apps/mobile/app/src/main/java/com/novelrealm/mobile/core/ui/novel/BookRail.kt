package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import java.text.NumberFormat

private const val PANORAMA_RATIO = 2f
private const val SHADE_MIX = 0.74f
private const val TEXT_SHADE = 0.94f
private const val ART_SHADE = 0.16f

data class BookRailItem(val key: String, val card: NovelGridCard, val actions: NovelGridActions)
data class BookRailSpec(val title: String, val items: List<BookRailItem>, val onSeeAll: (() -> Unit)? = null)

@Composable
fun BookRail(rail: BookRailSpec, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    if (rail.items.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Row(Modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.xs),
            verticalAlignment = Alignment.CenterVertically) {
            NrText(NrTextRole.Section, rail.title, Modifier.weight(1f))
            rail.onSeeAll?.let { NrIconButton(
                NrIconButtonSpec(stringResource(R.string.ui_rail_see_all_description, rail.title),
                Icons.AutoMirrored.Outlined.KeyboardArrowRight), it, owner = owner) }
        }

        BoxWithConstraints {
            val width = (maxWidth / 2.8f).coerceIn(NrSize.gridMin, NrSize.gridMin * 1.6f)
            LazyRow(contentPadding = PaddingValues(horizontal = NrSpace.lg),
                horizontalArrangement = Arrangement.spacedBy(NrLayout.gridGap)) {
                items(rail.items, key = { it.key }) { item ->
                    NrNovelCard(NrNovelCardSpec(item.card, artworkKey = item.key), item.actions,
                        Modifier.width(width), owner = owner)
                }
            }
        }
    }
}

data class ResumeHeroSpec(val book: NovelGridCard, val chapter: String, val chapterFraction: Float? = null,
    val actionLabel: String? = null, val artworkKey: String = book.title)

@Composable
fun ResumeHero(hero: ResumeHeroSpec, onResume: () -> Unit, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    val ink = owner.colors.onMedia
    val fraction = hero.chapterFraction?.takeIf(Float::isFinite)?.coerceIn(0f, 1f)
    val locale = LocalConfiguration.current.locales[0]
    val progress = fraction?.let { stringResource(R.string.ui_chapter_progress_state,
        NumberFormat.getPercentInstance(locale).format(it)) }

    BoxWithConstraints(modifier.fillMaxWidth().clip(NrShape.hero)
        .semantics { progress?.let { stateDescription = it } }
        .clickable(onClickLabel = hero.actionLabel ?: stringResource(R.string.common_resume), role = Role.Button,
            onClick = onResume)) {
        val tall = LocalDensity.current.fontScale >= 1.8f
        val minimum = (maxWidth / PANORAMA_RATIO).coerceIn(NrSize.gridMin, NrSize.expandedBar * 3)
        NovelArtwork(hero.book.coverUrl, null, Modifier.matchParentSize(),
            CoverFrame(shape = NrShape.hero, artworkKey = hero.artworkKey))
        PanoramaShade(hero.artworkKey, tall, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().heightIn(min = minimum).padding(NrSpace.lg),
            verticalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
                NrText(NrTextRole.Headline, hero.book.title, options = NrTextOptions(color = ink))
                NrText(NrTextRole.Secondary, hero.chapter, options = NrTextOptions(color = ink))
            }

            owner.ResumeFooter(fraction, Modifier.fillMaxWidth().padding(top = NrSpace.lg))
        }
    }
}

@Composable
private fun PanoramaShade(key: String, largeType: Boolean, modifier: Modifier = Modifier) {
    val tone = lerp(coverTone(key), NrPigment.black, SHADE_MIX)
    val endAlpha = if (largeType) SHADE_MIX else ART_SHADE
    val stops = listOf(tone.copy(alpha = TEXT_SHADE), tone.copy(alpha = SHADE_MIX), tone.copy(alpha = endAlpha))
    val horizontal = if (LocalLayoutDirection.current == LayoutDirection.Ltr) stops else stops.reversed()
    Box(modifier.background(Brush.horizontalGradient(horizontal))
        .background(Brush.verticalGradient(listOf(NrPigment.transparent, tone.copy(alpha = SHADE_MIX)))))
}

@Composable
private fun NrAppearance.ResumeFooter(fraction: Float?, modifier: Modifier = Modifier) {
    val colors = this.colors
    val scheme = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        NrIcon(NrIconSpec(Icons.Filled.PlayArrow, null),
            Modifier.size(NrSize.iconState).background(colors.onMedia, NrShape.circle)
            .padding(NrSpace.xs), tint = NrSharedTokens.Light.ink)

        fraction?.let {
            Box(Modifier.width(NrSize.touch).height(NrSpace.xs).clip(NrShape.pill).background(scheme.outline)) {
                Box(Modifier.fillMaxWidth(it).height(NrSpace.xs).background(colors.onMedia))
            }
        }
    }
}
