package com.novelrealm.mobile.core.ui.person

import com.novelrealm.client.model.MemberFaceResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.client.model.SuggestionKind
import com.novelrealm.client.model.SuggestionReasonResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrPillSize
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.profilecard.FollowPillSpec
import com.novelrealm.mobile.core.ui.profilecard.FollowRelation

/** The pill of a member's row: none on the viewer's own row, « Suivre en retour » for a follower not followed back. */
fun MemberSummaryResponse.followRelation(): FollowRelation? = when (relation) {
    MemberRelationStatus.FOLLOWING -> FollowRelation.Following
    MemberRelationStatus.REQUESTED -> FollowRelation.Pending
    MemberRelationStatus.NONE -> when {
        followsYou -> FollowRelation.FollowBack
        privateProfile -> FollowRelation.Request
        else -> FollowRelation.None
    }
    else -> null
}

fun MemberSummaryResponse.identity() = PersonIdentity(id, pseudo, avatarUrl)

fun MemberFaceResponse.identity() = PersonIdentity(id, pseudo, avatarUrl)

/** [followsYouMark] is false in the owner's own « Abonnés », where every row follows them. */
data class MemberRowLook(val busy: Boolean = false, val reason: PersonReason? = null,
    val followsYouMark: Boolean = true)

/** A full row: the bio, the marks and a dense follow pill. */
fun MemberSummaryResponse.toPersonRow(look: MemberRowLook = MemberRowLook()): PersonRowSpec {
    val self = relation == MemberRelationStatus.SELF
    val marks = PersonMarks(followsYou = followsYou && look.followsYouMark && !self, privateProfile, self)
    val trailing = followRelation()?.let {
        PersonTrailing.Follow(FollowPillSpec(it, look.busy, size = NrPillSize.Dense))
    }

    return PersonRowSpec(identity(), bio, marks, look.reason, trailing ?: PersonTrailing.None)
}

/** A compact row, as a search lists names: the relation in a word at the end. */
fun MemberSummaryResponse.toCompactRow(): PersonRowSpec =
    PersonRowSpec(identity(), marks = PersonMarks(privateProfile = privateProfile),
        trailing = relationLabel(relation, followsYou)?.let { PersonTrailing.Relation(it) } ?: PersonTrailing.None)

fun relationLabel(relation: MemberRelationStatus?, followsYou: Boolean): UiText? = when {
    relation == MemberRelationStatus.FOLLOWING -> UiText.Resource(R.string.ui_follow_following_label)
    relation == MemberRelationStatus.REQUESTED -> UiText.Resource(R.string.ui_follow_pending_label)
    followsYou -> UiText.Resource(R.string.ui_person_follows_you_label)
    else -> null
}

/** A member who only follows the viewer gets no reason line: the « Vous suit » mark says it. */
fun SuggestionReasonResponse.toPersonReason(): PersonReason? = when (kind) {
    SuggestionKind.SHARED_NOVELS -> PersonReason.SharedNovels(novels.map { NovelFace(it.id, it.title, it.coverUrl) },
        novelCount)
    SuggestionKind.FOLLOWED_BY -> PersonReason.FollowedBy(faces.map { it.identity() }, faceCount)
    SuggestionKind.ACTIVE -> PersonReason.Active
    else -> null
}
