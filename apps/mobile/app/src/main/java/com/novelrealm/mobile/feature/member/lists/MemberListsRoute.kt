package com.novelrealm.mobile.feature.member.lists

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.account.MemberListTab
import kotlinx.serialization.Serializable

/**
 * The lists of [memberId], opened on [tab]: « Abonnés » and « Abonnements », with « En commun » first for a visitor
 * when [known] says the viewer follows some of the member's followers; or the owner's requests. [fresh] rows at the top
 * of « Abonnés » are new followers, which flash once.
 */
@Serializable
data class MemberListsRoute(
    val memberId: Long,
    val pseudo: String = "",
    val tab: MemberListTab = MemberListTab.Followers,
    val owner: Boolean = false,
    val fresh: Int = 0,
    val known: Boolean = false,
) : NavKey

data class MemberListsNavigation(
    val onBack: () -> Unit,
    val onProfile: (Long) -> Unit,
    val onMessage: (Long) -> Unit,
    val onReport: (memberId: Long, pseudo: String) -> Unit,
    val onLists: (MemberListsRoute) -> Unit,
    val onSearch: () -> Unit,
)

internal val MemberListsRoute.tabs: List<MemberListTab>
    get() = when {
        tab == MemberListTab.Received || tab == MemberListTab.Sent -> listOf(MemberListTab.Received, MemberListTab.Sent)
        owner -> listOf(MemberListTab.Followers, MemberListTab.Following)
        known || tab == MemberListTab.Known ->
            listOf(MemberListTab.Known, MemberListTab.Followers, MemberListTab.Following)
        else -> listOf(MemberListTab.Followers, MemberListTab.Following)
    }

internal val MemberListTab.label: String
    get() = when (this) {
        MemberListTab.Known -> "En commun"
        MemberListTab.Followers -> "Abonnés"
        MemberListTab.Following -> "Abonnements"
        MemberListTab.Received -> "Reçues"
        MemberListTab.Sent -> "Envoyées"
    }

internal val MemberListTab.placeholder: String
    get() = when (this) {
        MemberListTab.Following -> "Rechercher dans les abonnements"
        MemberListTab.Received, MemberListTab.Sent -> "Rechercher dans les demandes"
        else -> "Rechercher dans les abonnés"
    }
