package com.novelrealm.mobile.feature.library.categoryedit

/** What the buttons of a category's row do. */
internal data class CategoryListItemActions(val onRename: () -> Unit, val onDelete: () -> Unit)
