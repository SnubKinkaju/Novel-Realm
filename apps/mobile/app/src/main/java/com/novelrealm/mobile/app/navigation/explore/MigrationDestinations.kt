package com.novelrealm.mobile.app.navigation.explore

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.explore.migratenovels.MigrateNovelsNavigation
import com.novelrealm.mobile.feature.explore.migratenovels.MigrateNovelsRoute
import com.novelrealm.mobile.feature.explore.migratenovels.MigrateNovelsScreen
import com.novelrealm.mobile.feature.explore.migratesearch.MigrateSearchNavigation
import com.novelrealm.mobile.feature.explore.migratesearch.MigrateSearchRoute
import com.novelrealm.mobile.feature.explore.migratesearch.MigrateSearchScreen
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigNavigation
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigRoute
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigScreen
import com.novelrealm.mobile.feature.explore.migrationlist.MigrationListNavigation
import com.novelrealm.mobile.feature.explore.migrationlist.MigrationListRoute
import com.novelrealm.mobile.feature.explore.migrationlist.MigrationListScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute

/**
 * Mihon's migration: the novels of a source, the choice of the target sources, then the list of the novels and their
 * matches, or the manual search of a single novel. The choice gives way to what it leads to, as in Mihon.
 */
internal fun EntryProviderScope<NavKey>.migrationDestinations(stack: RouteStack) {
    screen<MigrateNovelsRoute>(stack) { nav ->
        MigrateNovelsScreen(MigrateNovelsNavigation(nav.back, onOpenNovel = { nav.navigate(NovelDetailRoute(it)) },
            onContinue = { ids -> nav.navigate(MigrationConfigRoute(ids)) }))
    }

    screen<MigrationConfigRoute>(stack) { nav ->
        MigrationConfigScreen(nav.route(), MigrationConfigNavigation(nav.back,
            onSearch = { id -> nav.replace(MigrateSearchRoute(id)) },
            onStart = { ids, extraQuery -> nav.replace(MigrationListRoute(ids, extraQuery)) }))
    }

    screen<MigrationListRoute>(stack) { nav ->
        MigrationListScreen(MigrationListNavigation(nav.back,
            onOpenNovel = { nav.navigate(NovelDetailRoute(it)) },
            onOpenSourceNovel = { sourceId, novel -> nav.navigate(novel.route(sourceId)) },
            onSearchManually = { id -> nav.navigate(MigrateSearchRoute(id, fromList = true)) }))
    }

    screen<MigrateSearchRoute>(stack) { nav ->
        MigrateSearchScreen(MigrateSearchNavigation(nav.back,
            onOpenSourceNovel = { sourceId, novel -> nav.navigate(novel.route(sourceId)) },
            onMigrated = { novelId -> nav.replace(NovelDetailRoute(novelId)) }))
    }
}

private fun EntryNavigator.replace(route: NavKey) = move {
    pop()
    push(route)
}
