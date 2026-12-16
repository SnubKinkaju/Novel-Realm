package com.novelrealm.mobile.app.navigation.library

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchRoute
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigRoute
import com.novelrealm.mobile.feature.library.category.CategoryRoute
import com.novelrealm.mobile.feature.library.category.CategoryScreen
import com.novelrealm.mobile.feature.library.overview.LibraryNavigation
import com.novelrealm.mobile.feature.novel.overview.NovelRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.settings.library.SettingsLibraryNavigation
import com.novelrealm.mobile.feature.settings.library.SettingsLibraryRoute
import com.novelrealm.mobile.feature.settings.library.SettingsLibraryScreen

/** The screens of the library over the shell: its categories, and its settings, which open them too. */
internal fun EntryProviderScope<NavKey>.libraryDestinations(stack: RouteStack) {
    screen<CategoryRoute>(stack) { nav -> CategoryScreen(nav.back) }
    screen<SettingsLibraryRoute>(stack) { nav ->
        SettingsLibraryScreen(SettingsLibraryNavigation(nav.back) { nav.navigate(CategoryRoute) })
    }
}

/** Where the Library tab leads through [open]: a novel, its next chapter, the categories, a search, a migration. */
internal fun libraryNavigation(open: (Any) -> Unit) = LibraryNavigation(
    onOpenNovel = { open(NovelRoute(it, fromSource = false)) },
    onOpenChapter = { open(ReaderRoute(it)) },
    onEditCategories = { open(CategoryRoute) },
    onGlobalSearch = { open(GlobalSearchRoute(it)) },
    onMigrate = { open(MigrationConfigRoute(it)) },
)
