package com.novelrealm.mobile.core.data.library.shelf

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.category.GetCategories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The categories the member made, as their screen lists and edits them: Mihon's default category is never listed. */
class CategoryEditRepository(private val getCategories: GetCategories, private val edits: CategoryEdits) {

    fun categories(): Flow<List<Category>> =
        getCategories.subscribe().map { all -> all.filterNot { it.isSystemCategory } }

    suspend fun create(name: String) {
        edits.createCategoryWithName.await(name)
    }

    suspend fun rename(categoryId: Long, name: String) {
        edits.renameCategory.await(categoryId, name)
    }

    suspend fun reorder(category: Category, newIndex: Int) {
        edits.reorderCategory.await(category, newIndex)
    }

    suspend fun delete(categoryId: Long) {
        edits.deleteCategory.await(categoryId)
    }

    /** Gives every category the library's order, once the categories no longer keep their own. */
    suspend fun resetFlags() {
        edits.resetCategoryFlags.await()
    }
}
