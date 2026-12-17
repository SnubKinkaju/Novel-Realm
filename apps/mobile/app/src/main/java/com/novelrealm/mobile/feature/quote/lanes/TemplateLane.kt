package com.novelrealm.mobile.feature.quote.lanes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.designsystem.editor.NrThumb
import com.novelrealm.mobile.core.designsystem.editor.NrThumbEvents
import com.novelrealm.mobile.core.designsystem.editor.NrThumbItem
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.LookCommand
import com.novelrealm.mobile.feature.quote.stage.StageContext
import com.novelrealm.mobile.feature.quote.stage.aspect
import com.novelrealm.mobile.feature.quote.thumbnail.LaneThumb

private val ADD = NrSize.touch - NrSpace.sm

/**
 * The strip of the template tool: the five templates, then the saved looks, each printed with the reader's text,
 * cover and tint. A tap turns the card to it, a long press forgets a saved look, "+" saves the current one.
 */
@Composable
internal fun TemplateLane(context: StageContext, modifier: Modifier = Modifier) {
    val state = context.state
    val looks = state.pagerLooks
    val index = state.pagerIndex
    val list = rememberLazyListState(index)
    val haptics = rememberNrHaptics()
    val width = NrSize.field * (state.card?.ratio?.aspect ?: 1f)

    LaunchedEffect(index) { list.animateScrollToItem(index) }

    LazyRow(modifier, list, PaddingValues(horizontal = NrSpace.lg), horizontalArrangement =
        Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(looks, key = { position, _ -> position }) { position, look ->
            val thumb = state.strip.getOrNull(position)
            val gap = if (position == CardTemplateId.entries.size) Modifier.padding(start = NrSpace.sm) else Modifier

            ThumbOf(thumb, NrThumb(null, width, label(position, look.template), position == index),
                lookEvents(context, position, haptics), gap)
        }

        item(key = "add") { AddLook(context, haptics) }
    }
}

@Composable
private fun ThumbOf(thumb: LaneThumb?, base: NrThumb, events: NrThumbEvents, modifier: Modifier = Modifier) {
    val image = remember(thumb?.bitmap) { thumb?.bitmap?.asImageBitmap() }

    NrThumbItem(base.copy(image = image), events, modifier)
}

private fun lookEvents(context: StageContext, position: Int, haptics: NrHaptics): NrThumbEvents {
    val state = context.state
    val look = state.pagerLooks[position]
    val saved = position - CardTemplateId.entries.size

    return NrThumbEvents(onClick = {
        if (position != state.pagerIndex) context.onAction(ForgeAction.Edit(CardEdit.Look(look)))
    }, onLongClick = if (saved < 0) null else {
        {
            haptics.longPress()
            context.onAction(ForgeAction.Looks(LookCommand.Remove(look, saved)))
        }
    })
}

@Composable
private fun AddLook(context: StageContext, haptics: NrHaptics) {
    val full = context.state.looks.size >= CardArchive.MAX_LOOKS
    val colors = context.appearance.colors
    val description = stringResource(R.string.quote_template_save_description)

    Box(Modifier.sizeIn(minWidth = NrSize.touch, minHeight = NrSize.touch).clip(NrShape.circle)
        .clickable(role = Role.Button) {
            if (full) haptics.reject() else context.onAction(ForgeAction.Looks(LookCommand.Save))
        }
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(ADD).alpha(if (full) FAINT else 1f).background(colors.surfaceRaised, NrShape.circle),
            contentAlignment = Alignment.Center) {
            NrIcon(NrIconSpec(Icons.Outlined.Add, null), tint = colors.ink)
        }
    }
}

@Composable
private fun label(position: Int, template: CardTemplateId): String {
    val saved = position - CardTemplateId.entries.size

    return if (saved >= 0) stringResource(R.string.quote_template_saved_label, saved + 1)
    else stringResource(template.label)
}

/** The resource id of the name of a card template. */
internal val CardTemplateId.label: Int get() = when (this) {
    CardTemplateId.VOILE -> R.string.quote_template_veil_label
    CardTemplateId.FENETRE -> R.string.quote_template_window_label
    CardTemplateId.LUEUR -> R.string.quote_template_glow_label
    CardTemplateId.CONTREJOUR -> R.string.quote_template_backlight_label
    CardTemplateId.PAGE -> R.string.quote_template_page_label
}
