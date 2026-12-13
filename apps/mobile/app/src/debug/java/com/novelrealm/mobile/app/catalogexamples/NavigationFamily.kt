package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.app.catalog.CatalogChoices
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.app.shell.TopLevelDestination
import com.novelrealm.mobile.core.designsystem.navigation.NavigationBar
import com.novelrealm.mobile.core.designsystem.navigation.NavigationDestination
import com.novelrealm.mobile.core.designsystem.navigation.NavigationItems
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private val counts = listOf(0L, 9L, 10L, 100L)

internal val NavigationFamily = CatalogFamily("Navigation") {
    var selected by rememberSaveable { mutableStateOf(TopLevelDestination.Recents) }
    var badge by rememberSaveable { mutableIntStateOf(counts.lastIndex) }

    Column(verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        Column(Modifier.padding(NrSpace.lg)) {
            this@CatalogFamily.CatalogChoices("Notifications non lues", counts.map { it.toString() }, badge) { badge =
                it }
        }

        val destinations = TopLevelDestination.entries.map { tab ->
            val count = if (tab == TopLevelDestination.Feed) counts[badge] else 0L
            NavigationDestination(tab, stringResource(tab.label), tab.outline, tab.icon, count,
                if (count > 0) "$count notifications non lues" else null)
        }

        NavigationBar(NavigationItems(destinations, selected) { selected = it })
    }
}
