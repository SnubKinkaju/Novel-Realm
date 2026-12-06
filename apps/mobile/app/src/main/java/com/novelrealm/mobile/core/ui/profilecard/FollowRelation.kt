package com.novelrealm.mobile.core.ui.profilecard

/** [label] is what the control shows, [action] what a tap does, as a screen reader and a held finger say it. */
enum class FollowRelation(val label: String, val action: String) {
    None("Suivre", "Suivre"),
    Request("Suivre", "Demander à suivre"),
    FollowBack("Suivre en retour", "Suivre en retour"),
    Pending("En attente", "Annuler la demande"),
    Following("Abonné", "Se désabonner"),
}
