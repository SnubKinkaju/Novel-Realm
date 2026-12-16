package com.novelrealm.mobile.feature.library.category

import com.novelrealm.mobile.core.data.category.Category

sealed interface CategoryAction {
    data class ShowDialog(val dialog: CategoryDialog) : CategoryAction

    data object DismissDialog : CategoryAction

    data class Create(val name: String) : CategoryAction

    data class Rename(val category: Category, val name: String) : CategoryAction

    data class Delete(val categoryId: Long) : CategoryAction

    data class ChangeOrder(val category: Category, val newIndex: Int) : CategoryAction
}
