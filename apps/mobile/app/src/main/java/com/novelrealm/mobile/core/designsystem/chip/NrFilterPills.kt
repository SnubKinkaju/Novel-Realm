package com.novelrealm.mobile.core.designsystem.chip

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

/**
 * A quiet filter at the head of a list: one small pill per choice, the chosen one filled in the ink of the page, the
 * others ringed with a hairline, as the filters of Instagram's messages. A choice's [NrChoice.count] rides at its end
 * in a small accent pill. It leaves the tabs above it the only tabs. In a row that scrolls, [followSelection] brings
 * the chosen pill into view each time the choice changes, as when a pager the pills stand for moves under a swipe.
 */
@Composable
fun <T> NrFilterPills(group: NrChoiceGroup<T>, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    followSelection: Boolean = false) {
    if (group.options.isEmpty()) return

    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(NrSpace.sm),
        verticalAlignment = Alignment.CenterVertically) {
        group.options.forEach { option ->
            FilterPill(option, option.id == group.selected, followSelection) { onSelect(option.id) }
        }
    }
}

@Composable
private fun <T> FilterPill(choice: NrChoice<T>, selected: Boolean, follow: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberNrHaptics()
    val motion = platformMotion()
    val fill by animateColorAsState(if (selected) colors.onSurface else Color.Transparent,
        motion.effect(Duration.fast), label = "pill fill")
    val ink by animateColorAsState(if (selected) colors.surface else colors.onSurface,
        motion.effect(Duration.fast), label = "pill ink")
    val ring = if (selected) Color.Transparent else colors.outlineVariant
    val count = choice.count?.takeIf { it > 0 }
    val description = count?.let { "${choice.label}, $it" } ?: choice.label
    val reveal = rememberPillReveal(follow, selected)

    Box(Modifier.bringIntoViewRequester(reveal).minimumInteractiveComponentSize().clip(NrShape.pill).background(fill)
        .border(NrLayout.hairline, ring, NrShape.pill)
        .selectable(selected, choice.enabled, Role.RadioButton) {
            if (!selected) {
                haptics.tick()
                onSelect()
            }
        }.clearAndSetSemantics { contentDescription = description }.heightIn(min = NrSize.iconState)
        .padding(start = NrSpace.lg, end = if (count == null) NrSpace.lg else NrSpace.md),
        contentAlignment = Alignment.Center) {
        PillLabel(choice.label, count, selected, ink)
    }
}

/** Brings the pill into view each time it becomes the chosen one, when it [follow]s the choice. */
@Composable
private fun rememberPillReveal(follow: Boolean, selected: Boolean): BringIntoViewRequester {
    val reveal = remember { BringIntoViewRequester() }

    LaunchedEffect(follow, selected) { if (follow && selected) reveal.bringIntoView() }

    return reveal
}

/** The label of a pill in its [ink], and its [count] at its end when there is one. */
@Composable
private fun PillLabel(label: String, count: Long?, selected: Boolean, ink: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)

        if (count != null) CountPill(count, selected)
    }
}

/** The count of a pill: in the accent on a ringed pill, in the page's colours on the chosen one. */
@Composable
private fun CountPill(count: Long, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val fill = if (selected) colors.surface else colors.primary
    val ink = if (selected) colors.onSurface else colors.onPrimary

    Box(Modifier.sizeIn(minWidth = NrSize.iconInline, minHeight = NrSize.iconInline).clip(NrShape.pill)
        .background(fill).padding(horizontal = NrSpace.xs), contentAlignment = Alignment.Center) {
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = ink, fontWeight = FontWeight.Bold,
            maxLines = 1)
    }
}
