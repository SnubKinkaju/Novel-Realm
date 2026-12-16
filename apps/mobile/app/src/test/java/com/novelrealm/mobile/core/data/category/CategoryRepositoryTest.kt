package com.novelrealm.mobile.core.data.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.sync.PulledValue
import com.novelrealm.mobile.core.data.sync.SyncRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRepositoryTest {

    private suspend fun DatabaseFixture.withCategories(vararg names: String): CategoryRepository {
        val repository = CategoryRepository(handler)

        repository.insertAll(names.map { NewCategory(it, 0) })

        return repository
    }

    @Test
    fun aNewCategoryComesLastWithAUuidOfItsOwn() = runTest {
        val repository = DatabaseFixture.open().withCategories("Summer", "Winter")
        val categories = repository.getAll()

        assertEquals(listOf("", "Summer", "Winter"), categories.map { it.name })
        assertEquals(listOf(-1L, 0L, 1L), categories.map { it.order })
        assertEquals(3, categories.map { it.uuid }.toSet().size)
        assertEquals(categories, repository.getAllAsFlow().first())
    }

    @Test
    fun aReorderGivesDistinctPositionsToCategoriesThatShareOne() = runTest {
        val fixture = DatabaseFixture.open()
        val repository = fixture.withCategories("Summer", "Winter", "Spring")
        val (summer, winter, spring) = repository.getAll().drop(1)

        val fromTablet = PulledValue.CategoryOrder(spring.uuid, 0, Long.MAX_VALUE / 2)

        SyncRepository(fixture.handler).applyPulled(listOf(fromTablet))

        val shared = repository.getAll().filter { it.id == summer.id || it.id == spring.id }

        assertEquals(listOf(0L, 0L), shared.map { it.order })

        repository.updateAllOrders(listOf(spring.id, winter.id))

        assertEquals(listOf(spring.id, winter.id, summer.id), repository.getAll().drop(1).map { it.id })
        assertEquals(listOf(0L, 1L, 2L), repository.getAll().drop(1).map { it.order })
    }

    @Test
    fun aReorderStampsOnlyTheCategoriesThatMoved() = runTest {
        val fixture = DatabaseFixture.open()
        val repository = fixture.withCategories("Summer", "Winter", "Spring")
        val (summer, winter, spring) = repository.getAll().drop(1)
        val queries = fixture.database.categoryQueries
        val before = queries.getCategory(summer.id).awaitAsOne().order_modified_at

        repository.updateAllOrders(listOf(summer.id, spring.id, winter.id))

        assertEquals(before, queries.getCategory(summer.id).awaitAsOne().order_modified_at)
        assertTrue(queries.getCategory(spring.id).awaitAsOne().order_modified_at > before)
    }

    @Test
    fun aPlaceholderStaysHiddenUntilItsCategoryArrives() = runTest {
        val fixture = DatabaseFixture.open()

        fixture.database.categoryQueries.insertPlaceholder("waiting")

        val repository = CategoryRepository(fixture.handler)

        assertEquals(listOf(0L), repository.getAll().map { it.id })
        assertTrue(fixture.database.categoryQueries.getDirtyCategories().awaitAsList().isEmpty())
    }

    @Test
    fun aDeletedCategoryIsHiddenAndTravelsAsATombstone() = runTest {
        val fixture = DatabaseFixture.open()
        val repository = fixture.withCategories("Summer")
        val summer = repository.getAll().last()

        repository.delete(summer.id)

        val stamp = fixture.profiles.current().hlc.last()

        repository.delete(Category.UNCATEGORIZED_ID)

        val row = fixture.database.categoryQueries.getCategory(summer.id).awaitAsOne()

        assertEquals(listOf(0L), repository.getAll().map { it.id })
        assertEquals(stamp, row.deleted_at)
        assertTrue(row.sync_dirty)
        assertNull(fixture.database.categoryQueries.getCategory(0).awaitAsOne().deleted_at)
    }

    @Test
    fun aRenameAndNewFlagsAreStamped() = runTest {
        val fixture = DatabaseFixture.open()
        val repository = fixture.withCategories("Summer", "Winter")
        val summer = repository.getAll()[1]

        repository.updateName(summer.id, "Late summer")
        repository.updateFlags(summer.id, 4)

        assertEquals(Category(summer.id, summer.uuid, "Late summer", summer.order, 4), repository.get(summer.id))

        repository.updateAllFlags(8)

        assertEquals(listOf(0L, 8L, 8L), repository.getAll().map { it.flags })
    }
}
