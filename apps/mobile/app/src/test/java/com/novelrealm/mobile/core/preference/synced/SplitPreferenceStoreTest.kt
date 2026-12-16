package com.novelrealm.mobile.core.preference.synced

import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SplitPreferenceStoreTest {

    private val device = InMemoryPreferenceStore()
    private val synced = InMemoryPreferenceStore()
    private val store = SplitPreferenceStore(device, synced)

    @Test
    fun theAllowListedKeysGoToTheSyncedStoreAndEveryOtherToTheDevice() {
        store.getBoolean(SyncedPreferenceKey.PURE_BLACK.key).set(true)
        store.getString(SyncedPreferenceKey.DEFAULT_CATEGORY.key).set("uuid")
        store.getStringSet("source_languages").set(setOf("fr"))
        store.getLong("last_catalogue_source").set(4)

        assertEquals(mapOf("pureBlack" to true, "defaultCategory" to "uuid"), synced.getAll())
        assertEquals(mapOf("source_languages" to setOf("fr"), "last_catalogue_source" to 4L), device.getAll())
        assertFalse(device.getBoolean(SyncedPreferenceKey.PURE_BLACK.key).isSet())
    }

    @Test
    fun aStoreSharedByBothSidesListsEachKeyOnce() {
        val shared = InMemoryPreferenceStore()
        val split = SplitPreferenceStore(shared, shared)

        split.getInt(SyncedPreferenceKey.READER_MARGIN.key).set(24)
        split.getInt("pref_library_columns_portrait_key").set(3)

        assertEquals(mapOf("reader.margin" to 24, "pref_library_columns_portrait_key" to 3), split.getAll())
    }
}
