package com.novelrealm.mobile.core.ui.person

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.compactTouchTarget
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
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
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.profilecard.FollowPill
import com.novelrealm.mobile.core.ui.profilecard.FollowPillSpec
import com.novelrealm.mobile.core.ui.profilecard.FollowRelation

/**
 * The width of a suggestion card and its least height: the 12 dp padding twice, the 64 dp avatar, the name, two lines
 * of reason, 4 dp and the 32 dp pill, 8 dp apart. A larger font makes every card taller alike.
 */
internal val PersonCardWidth = NrSocialGeometry.cardWidth
internal val PersonCardHeight = NrSocialGeometry.cardHeight
private val DismissTarget = NrSpace.section
private val DismissReach = NrSpace.xs

data class PersonCardEvents(val row: PersonRowEvents, val dismiss: () -> Unit)

/** A card of a suggestion carousel: what [PersonRowSpec] says of the member, centred, with its own cross. */
@Composable
fun PersonCard(spec: PersonRowSpec, events: PersonCardEvents, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val person = spec.person
    val line = spec.reason?.text()?.personDetail() ?: spec.bio?.foldedBio()?.let { AnnotatedString(it) }

    Box(modifier.width(PersonCardWidth)) {
        Column(Modifier.fillMaxWidth().heightIn(min = PersonCardHeight).clip(NrShape.large)
            .border(BorderStroke(NrLayout.hairline, if (pressed) colors.outline else colors.outlineVariant),
                NrShape.large)
            .nrPress(
                NrPressActions(stringResource(R.string.ui_person_open_description), events.row.open,
                    stringResource(R.string.ui_person_more_description), events.row.hold), source)
            .padding(NrSpace.md), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
            UserAvatar(AvatarIdentity(person.id, person.pseudo, person.avatarUrl), NrAvatarSize.card)
            NrText(NrTextRole.Item, person.pseudo,
                options = NrTextOptions(fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis))
            NrText(NrTextRole.Meta, line ?: AnnotatedString(""),
                options = NrTextOptions(color = colors.onSurfaceVariant, textAlign = TextAlign.Center, minLines = 2,
                    maxLines = 2, overflow = TextOverflow.Ellipsis))
            Spacer(Modifier.height(NrSpace.xs))

            (spec.trailing as? PersonTrailing.Follow)?.let { FollowPill(it.state.short(), events.row.follow) }
        }

        Box(Modifier.align(Alignment.TopEnd).offset(DismissReach, -DismissReach)
            .compactTouchTarget(DismissTarget, DismissTarget)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_person_hide_description),
                onClick = events.dismiss),
            contentAlignment = Alignment.Center) {
            NrIcon(NrIconSpec(Icons.Outlined.Close, stringResource(R.string.ui_person_hide_description)),
                Modifier.size(NrSize.iconMeta), tint = colors.onSurfaceVariant)
        }
    }
}

/** « Suivre en retour » does not fit a card's width: a card says « Suivre », the command stays the row's. */
private fun FollowPillSpec.short(): FollowPillSpec =
    if (relation == FollowRelation.FollowBack) copy(relation = FollowRelation.None) else this
