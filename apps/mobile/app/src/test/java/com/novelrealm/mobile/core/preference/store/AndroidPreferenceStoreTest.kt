package com.novelrealm.mobile.core.preference.store

import android.content.Context
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// The file of Android itself, so that a value of another type throws as it does on a phone.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class AndroidPreferenceStoreTest {

    private val file = RuntimeEnvironment.getApplication().getSharedPreferences("store-test", Context.MODE_PRIVATE)
    private val store = AndroidPreferenceStore(file)

    @Test
    fun eachPrimitiveReadsItsDefaultThenWhatWasWrittenAsAnotherHolderOfItsKeySeesIt() {
        val text = store.getString("text", "none")
        val long = store.getLong("long", -1)
        val int = store.getInt("int", 2)
        val float = store.getFloat("float", 1.5f)
        val boolean = store.getBoolean("boolean", true)
        val set = store.getStringSet("set", setOf("a"))

        assertEquals(listOf("none", -1L, 2, 1.5f, true, setOf("a")), listOf(text, long, int, float, boolean, set)
            .map { it.get() })

        text.set("some")
        long.set(7)
        int.set(3)
        float.set(2.25f)
        boolean.set(false)
        set.set(setOf("b", "c"))

        val reopened = AndroidPreferenceStore(file)

        assertEquals("some", reopened.getString("text").get())
        assertEquals(7L, reopened.getLong("long").get())
        assertEquals(3, reopened.getInt("int").get())
        assertEquals(2.25f, reopened.getFloat("float").get())
        assertFalse(reopened.getBoolean("boolean", true).get())
        assertEquals(setOf("b", "c"), reopened.getStringSet("set").get())
    }

    @Test
    fun theObjectsGoThroughTheirSerializers() {
        val ids = store.getLongArray("ids", emptyList())
        val tri = store.getEnum("tri", TriStateFilter.DISABLED)
        val tris = store.getEnumSet("tris", emptySet<TriStateFilter>())
        val bits = store.getObjectFromInt("bits", 0, { it * 2 }, { it / 2 })

        ids.set(listOf(3L, 1L, 2L))
        tri.set(TriStateFilter.ENABLED_NOT)
        tris.set(setOf(TriStateFilter.ENABLED_IS, TriStateFilter.DISABLED))
        bits.set(21)

        assertEquals("3,1,2", file.getString("ids", null))
        assertEquals(listOf(3L, 1L, 2L), ids.get())
        assertEquals(TriStateFilter.ENABLED_NOT, tri.get())
        assertEquals(setOf(TriStateFilter.ENABLED_IS, TriStateFilter.DISABLED), tris.get())
        assertEquals(42, file.getInt("bits", 0))
        assertEquals(21, bits.get())
    }

    @Test
    fun aNameNoConstantHasAnyMoreReadsAsTheDefault() {
        file.edit().putString("tri", "GONE").putStringSet("tris", setOf("GONE", "ENABLED_IS")).commit()

        assertEquals(TriStateFilter.DISABLED, store.getEnum("tri", TriStateFilter.DISABLED).get())
        assertEquals(setOf(TriStateFilter.ENABLED_IS), store.getEnumSet("tris", emptySet<TriStateFilter>()).get())
    }

    @Test
    fun aValueOfAnotherTypeGivesWayToTheDefaultAndLeavesTheFile() {
        file.edit().putString("count", "seven").commit()

        val count = store.getInt("count", 3)

        assertEquals(3, count.get())
        assertFalse(count.isSet())
    }

    @Test
    fun theChangesOfAPreferenceStartWithItsValueAndFollowOnlyItsKey() = runTest {
        val seen = mutableListOf<Int>()
        val count = store.getInt("count", 0)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { count.changes().collect(seen::add) }
        store.getInt("other").set(9)
        count.set(4)
        count.delete()

        assertEquals(listOf(0, 4, 0), seen)
    }

    @Test
    fun theFileListsWhatWasWrittenAndADeleteBringsBackTheDefault() {
        val name = store.getString("name", "anonymous")

        name.set("Lia")
        store.getBoolean("seen").set(true)

        assertEquals(mapOf("name" to "Lia", "seen" to true), store.getAll())

        name.delete()

        assertEquals("anonymous", name.get())
        assertTrue(store.getBoolean("seen").isSet())
    }
}
