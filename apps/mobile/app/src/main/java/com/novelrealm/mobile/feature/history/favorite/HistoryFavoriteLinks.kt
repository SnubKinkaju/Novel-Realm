package com.novelrealm.mobile.feature.history.favorite

/**
 * Where the dialogs of the heart lead: away once it is done, to a duplicate's page, to the migration of a duplicate,
 * to the categories.
 */
data class HistoryFavoriteLinks(
    val onDone: () -> Unit,
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenCategories: () -> Unit,
    val onMigrate: (novelId: Long) -> Unit,
)
