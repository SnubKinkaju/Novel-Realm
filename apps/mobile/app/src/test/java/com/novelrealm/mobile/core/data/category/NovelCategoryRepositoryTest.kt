package com.novelrealm.mobile.core.data.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelCategoryRepositoryTest {

    @Test
    fun settingTheCategoriesFlipsOnlyThePairsThatChange() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val categories = CategoryRepository(fixture.handler)
        val repository = NovelCategoryRepository(fixture.handler)

        categories.insertAll(listOf(NewCategory("Summer", 0), NewCategory("Winter", 0), NewCategory("Spring", 0)))

        val (summer, winter, spring) = categories.getAll().drop(1)

        repository.setNovelCategories(novel.id, listOf(summer.id, winter.id))

        val first = fixture.database.novel_categoryQueries.getMembershipsByNovelId(novel.id).awaitAsList()

        repository.setNovelCategories(novel.id, listOf(winter.id, spring.id, Category.UNCATEGORIZED_ID))

        val pairs = fixture.database.novel_categoryQueries.getMembershipsByNovelId(novel.id).awaitAsList()
            .associateBy { it.category_id }

        assertEquals(listOf(winter, spring), repository.getCategoriesByNovelId(novel.id))
        assertEquals(false, pairs.getValue(summer.id).member)
        assertEquals(first.single { it.category_id == winter.id }, pairs.getValue(winter.id))
        assertEquals(setOf(summer.id, winter.id, spring.id), pairs.keys)
    }

    @Test
    fun theCategoriesOfANovelLeaveOutTheDeletedOnes() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val other = fixture.novel("Other")
        val categories = CategoryRepository(fixture.handler)
        val repository = NovelCategoryRepository(fixture.handler)

        categories.insertAll(listOf(NewCategory("Summer", 0), NewCategory("Winter", 0)))

        val (summer, winter) = categories.getAll().drop(1)

        repository.setNovelCategories(novel.id, listOf(summer.id, winter.id))
        repository.setNovelCategories(other.id, listOf(winter.id))
        categories.delete(summer.id)

        assertEquals(listOf(winter), repository.getCategoriesByNovelIdAsFlow(novel.id).first())
        assertEquals(
            mapOf(novel.id to listOf(winter), other.id to listOf(winter)),
            repository.getCategoriesByNovelIds(listOf(novel.id, other.id)),
        )
    }
}
