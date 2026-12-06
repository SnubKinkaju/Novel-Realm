package com.novelrealm.mobile.feature.member.rows

import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.ui.person.MemberMenuItem

/**
 * What the rows of one tab show: the items of their menu, whether « Vous suit » marks a follower (never in the owner's
 * own « Abonnés », where everyone does) and the message of the empty tab.
 */
internal data class MemberTabLook(val menu: List<MemberMenuItem>, val followsYouMark: Boolean, val empty: NrMessage)

private val Visiting = listOf(MemberMenuItem.Message, MemberMenuItem.Mute, MemberMenuItem.Report)
private val Requests = listOf(MemberMenuItem.Message, MemberMenuItem.Report)

internal fun memberTabLook(tab: MemberListTab, owner: Boolean, pseudo: String): MemberTabLook = when (tab) {
    MemberListTab.Received -> MemberTabLook(Requests, false, NrMessage("Aucune demande en attente", ""))
    MemberListTab.Sent -> MemberTabLook(Requests, true, NrMessage("Aucune demande envoyée",
        "Vos demandes vers des profils privés apparaissent ici."))
    MemberListTab.Known -> MemberTabLook(Visiting, true, NrMessage("Vous ne suivez aucun abonné de $pseudo", ""))
    MemberListTab.Followers -> if (owner) {
        MemberTabLook(listOf(MemberMenuItem.Message, MemberMenuItem.RemoveFollower, MemberMenuItem.Mute,
            MemberMenuItem.Report), false, NrMessage("Personne ne vous suit encore",
            "Commentez un chapitre ou publiez dans le fil pour vous faire connaître."))
    } else {
        MemberTabLook(Visiting, true, NrMessage("$pseudo n’a pas encore d’abonné", ""))
    }
    MemberListTab.Following -> MemberTabLook(Visiting, true,
        NrMessage(if (owner) "Vous ne suivez personne" else "$pseudo ne suit personne", ""))
}
