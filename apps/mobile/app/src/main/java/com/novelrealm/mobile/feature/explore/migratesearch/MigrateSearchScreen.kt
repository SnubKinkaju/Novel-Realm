// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/migration/search/
// MigrateSearchScreen.kt.
// Modified for Novel Realm: the content of the global search of the app, without its filter of the sources, with the
// novels the server knows marked as in the global search; the header of a source opens nothing, where Mihon browses
// the source.
package com.novelrealm.mobile.feature.explore.migratesearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchContent
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchLinks
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchNavigation
import com.novelrealm.mobile.feature.explore.migrationdialogs.MigrateNovelDialog
import com.novelrealm.mobile.feature.explore.migrationdialogs.MigrateNovelEvents
import com.novelrealm.mobile.feature.explore.migrationdialogs.MigrateNovelPrompt
import com.novelrealm.mobile.feature.explore.shelving.BrowseLibraryPanel

@Composable
fun MigrateSearchScreen(navigation: MigrateSearchNavigation, modifier: Modifier = Modifier,
    viewModel: MigrateSearchViewModel = viewModel(factory = MigrateSearchViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val search = remember(navigation) {
        GlobalSearchNavigation(navigation.onBack, onOpenNovel = { sourceId, novel, _ ->
            onAction(MigrateSearchAction.Pick(sourceId, novel))
        }, onOpenSource = { _, _ -> })
    }

    SideEffect(state.outcome) {
        when (val outcome = state.outcome) {
            MigrateSearchOutcome.Picked -> navigation.onBack()
            is MigrateSearchOutcome.Migrated -> navigation.onMigrated(outcome.novelId)
            null -> Unit
        }
    }

    BrowseLibraryPanel { membership ->
        GlobalSearchContent(state.search, GlobalSearchLinks(search, membership),
            { onAction(MigrateSearchAction.Search(it)) }, modifier)
    }

    state.target?.let { target ->
        MigrateNovelDialog(MigrateNovelPrompt(target.flags, target.migrating, target.error?.resolve()),
            MigrateNovelEvents(
                onToggle = { onAction(MigrateSearchAction.ToggleFlag(it)) },
                onShow = { navigation.onOpenSourceNovel(target.sourceId, target.novel) },
                onMigrate = { onAction(MigrateSearchAction.Migrate(it)) },
                onDismiss = { onAction(MigrateSearchAction.DismissDialog) },
            ))
    }
}
