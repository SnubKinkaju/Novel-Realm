package com.novelrealm.mobile.core.database.driver

import com.novelrealm.mobile.core.data.source.novel.UpdateStrategy
import kotlin.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnAdaptersTest {

    @Test
    fun anEmptyListIsStoredAsAnEmptyStringAndReadBack() {
        assertEquals("", StringListColumnAdapter.encode(emptyList()))
        assertEquals(emptyList<String>(), StringListColumnAdapter.decode(""))
        assertEquals(listOf("Drama", "Slice of life"), StringListColumnAdapter.decode("Drama, Slice of life"))
    }

    @Test
    fun eachColumnReadsBackWhatItStored() {
        val memo = buildJsonObject { put("page", JsonPrimitive(3)) }
        val instant = Instant.fromEpochMilliseconds(1_700_000_000_123)

        assertEquals(memo, MemoColumnAdapter.decode(MemoColumnAdapter.encode(memo)))
        assertEquals(instant, InstantColumnAdapter.decode(InstantColumnAdapter.encode(instant)))
        assertEquals(UpdateStrategy.ONLY_FETCH_ONCE, UpdateStrategyColumnAdapter.decode(1))
        assertEquals(UpdateStrategy.ALWAYS_UPDATE, UpdateStrategyColumnAdapter.decode(9))
    }
}
