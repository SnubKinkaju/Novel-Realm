package com.novelrealm.mobile.app.catalogscenes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatar
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSpec
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.notice.NrArrivalNotice
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.row.NrStickySection
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal val books = listOf(
    CatalogBook("Les Marées d’Ardent", "Élise Moreau", R.drawable.catalog_wave),
    CatalogBook("Le Sommet rouge", "Lucien Tardieu", R.drawable.catalog_mountain),
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal val ListFamily = CatalogFamily("Listes", "lists") {
    val appearance = this

    var arrived by rememberSaveable { mutableIntStateOf(2) }
    LazyColumn(contentPadding = PaddingValues(vertical = NrSpace.sm)) {
        item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            NrArrivalNotice(arrived, { arrived = 0 }, owner = appearance)
        } }

        stickyHeader { NrStickySection("Aujourd’hui") }
        item { appearance.NrListRow(NrRowSpec("Mina a publié un avis", "Les Marées d’Ardent"),
            leading = { appearance.NrAvatar(NrAvatarSpec("Mina", 1)) },
            trailing = { NrBadge(NrBadgeSpec.Dot(), owner = appearance) }) }
        item { appearance.NrListRow(NrRowSpec("Camille a partagé une citation", "Le Sommet rouge"), leading = {
            appearance.NrAvatar(NrAvatarSpec("Camille", 4))
        }) }

        stickyHeader { NrStickySection("Bibliothèque") }
        item { appearance.NrListRow(NrRowSpec("Chapitres non lus"), trailing = { NrBadge(NrBadgeSpec.Count(103),
            owner = appearance) }) }
        item { appearance.NrListRow(NrRowSpec("Romans de mer"), trailing = { NrBadge(NrBadgeSpec.Status("Privée"),
            owner = appearance) }) }
    }
}
