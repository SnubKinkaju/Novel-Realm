package com.novelrealm.mobile.core.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.button.NrFixedPillWidth
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSize
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonBlock
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.profilecard.FollowPill
import com.novelrealm.mobile.core.ui.profilecard.FollowPillSpec

@Immutable
data class PersonIdentity(val id: Long, val pseudo: String, val avatarUrl: String?)

data class PersonMarks(val followsYou: Boolean = false, val privateProfile: Boolean = false, val self: Boolean = false)

/**
 * What ends a row: a follow pill, an outlined pill of one action such as « Débloquer », which the row's follow event
 * runs, a word for a compact row, or the two answers to a received request.
 */
sealed interface PersonTrailing {
    data object None : PersonTrailing
    data class Follow(val state: FollowPillSpec) : PersonTrailing
    data class Pill(val label: String, val clickLabel: String) : PersonTrailing
    data class Relation(val label: String) : PersonTrailing
    data class Answers(val busy: Boolean) : PersonTrailing
}

data class PersonRowSpec(val person: PersonIdentity, val bio: String? = null, val marks: PersonMarks = PersonMarks(),
    val reason: PersonReason? = null, val trailing: PersonTrailing = PersonTrailing.None)

data class PersonRowEvents(val open: () -> Unit, val hold: (() -> Unit)? = null, val follow: () -> Unit = {},
    val answer: (accept: Boolean) -> Unit = {}, val openLabel: String = "Ouvrir le profil")

/** The font scale from which a follow pill leaves the end of the row for a line of its own, under the text. */
private const val STACKED_SCALE = 1.5f

/**
 * One member, as Instagram lists the readers it suggests: the avatar, then two lines at most, the name and one muted
 * line that says the relation, the reason with its covers or faces, or else the bio; a follow pill of one width ends
 * the row, centred. A tap opens the profile, a long press the row's menu.
 */
@Composable
fun PersonRow(spec: PersonRowSpec, events: PersonRowEvents, modifier: Modifier = Modifier) {
    val person = spec.person
    val stacked = LocalDensity.current.fontScale >= STACKED_SCALE && spec.trailing is PersonTrailing.Follow
    val avatar = AvatarIdentity(person.id, person.pseudo, person.avatarUrl)

    Row(modifier.fillMaxWidth().nrPress(NrPressActions(events.openLabel, events.open, "Plus d’actions", events.hold))
        .heightIn(min = NrSize.twoLineRow).padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        UserAvatar(avatar, NrAvatarSize.row)

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            Identity(spec)
            DetailLine(spec)

            if (stacked) Trailing(spec.trailing, events)

            if (spec.trailing is PersonTrailing.Answers) Answers(spec.trailing, events)
        }

        if (!stacked) Trailing(spec.trailing, events)
    }
}

@Composable
private fun Identity(spec: PersonRowSpec) {
    val colors = MaterialTheme.colorScheme

    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(spec.person.pseudo, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)

        if (spec.marks.privateProfile) {
            Icon(Icons.Outlined.Lock, "Profil privé", Modifier.padding(start = NrSpace.xs).size(NrSize.iconMeta),
                tint = colors.onSurfaceVariant)
        }
    }
}

/** The second line: the covers or faces of the reason, then what [detail] says. */
@Composable
private fun DetailLine(spec: PersonRowSpec) {
    val text = spec.detail() ?: return

    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(NrSpace.sm - NrSpace.hair),
        Alignment.CenterVertically) {
        spec.reason?.let { ReasonFaces(it) }

        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * What the second line says: « Vous », « Vous suit » or the relation word of a compact row, then the reason, or the
 * bio when there is no reason; null when there is nothing to say.
 */
internal fun PersonRowSpec.detail(): AnnotatedString? {
    val relation = (trailing as? PersonTrailing.Relation)?.label
    val words = listOfNotNull("Vous".takeIf { marks.self }, "Vous suit".takeIf { marks.followsYou && !marks.self },
        relation).distinct()
    val lead = words.joinToString(" · ")
    val tail = reason?.text(capital = lead.isEmpty()) ?: bio?.foldedBio()?.let(::AnnotatedString)

    return when {
        lead.isEmpty() -> tail
        tail == null -> AnnotatedString(lead)
        else -> AnnotatedString("$lead · ") + tail
    }
}

@Composable
private fun Trailing(trailing: PersonTrailing, events: PersonRowEvents) {
    when (trailing) {
        is PersonTrailing.Follow -> FollowPill(trailing.state.copy(size = NrPillSize.Fixed), events.follow)
        is PersonTrailing.Pill -> NrPillButton(NrPillSpec(trailing.label, NrPillStyle.Outlined,
            clickLabel = trailing.clickLabel, size = NrPillSize.Fixed), events.follow)
        else -> Unit
    }
}

/** « Accepter » and « Refuser » under the text of a received request, as the inbox answers one. */
@Composable
private fun Answers(answers: PersonTrailing.Answers, events: PersonRowEvents) {
    Row(Modifier.padding(top = NrSpace.sm), horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        NrPillButton(NrPillSpec("Accepter", NrPillStyle.Filled, answers.busy, clickLabel = "Accepter la demande",
            size = NrPillSize.Dense), { events.answer(true) })
        NrPillButton(NrPillSpec("Refuser", NrPillStyle.Outlined, clickLabel = "Refuser la demande",
            size = NrPillSize.Dense), { events.answer(false) })
    }
}

private val Whitespace = Regex("\\s+")

/** A bio on the lines it is given: its runs of blanks, newlines included, fold into one space. */
internal fun String.foldedBio(): String? = trim().replace(Whitespace, " ").takeIf { it.isNotEmpty() }

private const val NAME_WIDTH = 0.6f
private const val LINE_WIDTH = 0.4f
private val NameHeight = 14.dp
private val LineGap = 6.dp
private val LineHeight = 12.dp

/** A [PersonRow] being loaded: the avatar, the name, one line and the pill, in the row's geometry. */
@Composable
fun PersonRowSkeleton(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = NrSize.twoLineRow)
        .padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        NrSkeletonBlock(Modifier.size(NrAvatarSize.row).clip(NrShape.circle))

        Column(Modifier.weight(1f)) {
            NrSkeletonBlock(Modifier.fillMaxWidth(NAME_WIDTH).height(NameHeight).clip(NrShape.tiny))
            NrSkeletonBlock(Modifier.padding(top = LineGap).fillMaxWidth(LINE_WIDTH).height(LineHeight)
                .clip(NrShape.tiny))
        }

        NrSkeletonBlock(Modifier.size(NrFixedPillWidth, NrPillSize.Fixed.height).clip(NrShape.pill))
    }
}

/** As many row skeletons as fill a screen, so a first load never shows one lone skeleton at the end of a list. */
@Composable
fun PersonSkeletonList(modifier: Modifier = Modifier, rows: Int = 8) {
    Column(modifier.clearAndSetSemantics { contentDescription = "Chargement" }) {
        repeat(rows) { PersonRowSkeleton() }
    }
}
