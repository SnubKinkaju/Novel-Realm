package com.novelrealm.mobile.core.ui.person

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.client.model.MemberSuggestionResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Curve
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

/** A few suggested readers as a section or a carousel draws them; [loading] shows skeletons in their place. */
data class SuggestionsView(val rows: List<MemberSuggestionResponse>, val busy: Set<Long> = emptySet(),
    val loading: Boolean = false, val skeletons: Int = 0)

/** [menu] is what a held suggestion offers, [pick] what an item does to the member. */
data class SuggestionEvents(
    val open: (PersonIdentity) -> Unit,
    val follow: (Long) -> Unit,
    val dismiss: (Long) -> Unit,
    val seeAll: () -> Unit,
    val menu: List<MemberMenuItem> = listOf(MemberMenuItem.StopSuggesting),
    val pick: (PersonIdentity, MemberMenuItem) -> Unit = { person, item ->
        if (item == MemberMenuItem.StopSuggesting) dismiss(person.id)
    },
)

private val SeeAllWidth = NrSocialGeometry.suggestionsWidth

private fun MemberSuggestionResponse.spec(view: SuggestionsView) =
    member.toPersonRow(MemberRowLook(member.id in view.busy, reason?.toPersonReason()))

private fun SuggestionEvents.of(suggestion: MemberSuggestionResponse): PersonRowEvents {
    val member = suggestion.member

    return PersonRowEvents({ open(member.identity()) }, follow = { follow(member.id) })
}

/** « Suggestions pour vous » in a column: full rows with their reason, then « Voir tout ». */
@Composable
fun SuggestionsSection(view: SuggestionsView, events: SuggestionEvents, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        ListGroupHeader(stringResource(R.string.ui_person_suggestions_title))

        if (view.loading) {
            PersonSkeletonList(rows = view.skeletons)
        } else {
            view.rows.forEach { suggestion ->
                key(suggestion.member.id) {
                    MemberRow(suggestion.spec(view), events.of(suggestion),
                        MemberMenuSpec(events.menu) { events.pick(suggestion.member.identity(), it) })
                }
            }
        }

        NrButton(NrButtonSpec(stringResource(R.string.ui_person_see_all_label), NrButtonKind.Text), events.seeAll,
            Modifier.padding(start = NrSpace.sm))
    }
}

/**
 * « Suggestions pour vous » as a row of cards that snaps from one to the next, ending on a « Voir tout » tile; a
 * profile closes it with [close] rather than opening the full list.
 */
@Composable
fun PersonCarousel(view: SuggestionsView, events: SuggestionEvents, modifier: Modifier = Modifier,
    close: (() -> Unit)? = null) {
    val list = rememberLazyListState()
    val reduced = rememberReducedMotion()

    Column(modifier.fillMaxWidth()) {
        CarouselHeader(events.seeAll, close)
        LazyRow(state = list, contentPadding = PaddingValues(horizontal = NrSpace.lg, vertical = NrSpace.sm),
            horizontalArrangement = Arrangement.spacedBy(NrLayout.rowGap),
            flingBehavior = rememberSnapFlingBehavior(list)) {
            items(view.rows, key = { it.member.id }) { suggestion ->
                val motion = if (reduced) Modifier else Modifier.animateItem(fadeInSpec = null,
                    placementSpec = tween(Duration.enter, easing = Curve.standard), fadeOutSpec = tween(Duration.exit))
                val person = suggestion.member.identity()
                val menu = MemberMenuSpec(events.menu) { events.pick(person, it) }

                MemberMenuHost(person.pseudo, menu, motion) { open ->
                    val card = PersonCardEvents(events.of(suggestion).copy(hold = open)) { events.dismiss(person.id) }
                    PersonCard(suggestion.spec(view), card)
                }
            }

            item(key = "see-all") { SeeAllTile(events.seeAll) }
        }
    }
}

@Composable
private fun CarouselHeader(seeAll: () -> Unit, close: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.sm, top = NrSpace.md, bottom = NrSpace.xs),
        verticalAlignment = Alignment.CenterVertically) {
        NrText(NrTextRole.Section, stringResource(R.string.ui_person_suggestions_title), Modifier.weight(1f),
            NrTextOptions(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface))

        if (close != null) {
            NrIconButton(NrIconButtonSpec(stringResource(R.string.common_close), Icons.Outlined.Close), close)
        } else {
            NrButton(NrButtonSpec(stringResource(R.string.ui_person_see_all_label), NrButtonKind.Text), seeAll)
        }
    }
}

@Composable
private fun SeeAllTile(seeAll: () -> Unit) {
    Column(Modifier.size(SeeAllWidth, PersonCardHeight).clickable(role = Role.Button, onClick = seeAll),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        NrIcon(NrIconSpec(Icons.AutoMirrored.Outlined.ArrowForward, null), Modifier.size(NrSize.iconAction))
        NrText(NrTextRole.Label, stringResource(R.string.ui_person_see_all_label),
            Modifier.padding(top = NrSpace.sm))
    }
}
