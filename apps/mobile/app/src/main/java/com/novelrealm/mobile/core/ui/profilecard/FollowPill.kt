package com.novelrealm.mobile.core.ui.profilecard

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrDensePillMinWidth
import com.novelrealm.mobile.core.designsystem.button.NrFixedPillWidth
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSize
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle

/**
 * The follow control of a profile's band, a suggestion card and a person row. On the band, as X draws it, a filled pill
 * invites and an outlined one says the link exists. In a list, as Instagram draws it, « Suivre » fills with the accent,
 * « Suivre en retour » takes a ring, and « Abonné » a quieter one that offers to undo the link while held.
 */
@Composable
fun FollowPill(spec: FollowPillSpec, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val relation = spec.relation
    val style = if (spec.size == NrPillSize.Compact) spec.bandStyle() else relation.listStyle()
    val action = stringResource(relation.action)
    val pressed = action.takeUnless { relation.invites }
    val width = when (spec.size) {
        NrPillSize.Dense -> Modifier.widthIn(min = NrDensePillMinWidth)
        NrPillSize.Fixed -> Modifier.widthIn(min = NrFixedPillWidth)
        NrPillSize.Compact -> Modifier
    }

    NrPillButton(NrPillSpec(stringResource(relation.label), style, spec.busy, pressed, action, spec.size), onChange,
        modifier.then(width))
}

private val FollowRelation.invites: Boolean
    get() = this == FollowRelation.None || this == FollowRelation.Request || this == FollowRelation.FollowBack

private fun FollowPillSpec.bandStyle(): NrPillStyle = when {
    relation.invites -> if (tinted) NrPillStyle.Accent else NrPillStyle.Filled
    relation == FollowRelation.Pending -> NrPillStyle.Muted
    else -> NrPillStyle.Outlined
}

private fun FollowRelation.listStyle(): NrPillStyle = when (this) {
    FollowRelation.None, FollowRelation.Request -> NrPillStyle.Accent
    FollowRelation.FollowBack -> NrPillStyle.Ringed
    FollowRelation.Following, FollowRelation.Pending -> NrPillStyle.Muted
}

/**
 * What a follow pill shows: [tinted] fills an invitation on a profile's band with the profile's colour rather than the
 * page's ink; [size] is [NrPillSize.Dense] on a card and [NrPillSize.Fixed] at the end of a person row.
 */
data class FollowPillSpec(val relation: FollowRelation, val busy: Boolean, val tinted: Boolean = false,
    val size: NrPillSize = NrPillSize.Compact)
