package com.novelrealm.mobile.core.data.preferences

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class OwnAvatarStoreTest {
    @Test
    fun theAvatarOfTheAccountIsKeptForTheNextLaunch() {
        val storage = InMemorySharedPreferences()

        OwnAvatarStore(storage).remember(7, "Lia", "/avatars/a.webp")

        assertEquals(OwnAvatar(7, "Lia", "/avatars/a.webp"), OwnAvatarStore(storage).avatar.value)
    }

    @Test
    fun anUnchangedAvatarIsNotWrittenAgain() {
        val store = OwnAvatarStore(InMemorySharedPreferences())
        store.remember(7, "Lia", "/avatars/a.webp")

        val kept = store.avatar.value

        store.remember(7, "Lia", "/avatars/a.webp")

        assertSame(kept, store.avatar.value)
    }

    @Test
    fun aDeletedAvatarLeavesNoPicture() {
        val storage = InMemorySharedPreferences()
        OwnAvatarStore(storage).remember(7, "Lia", "/avatars/a.webp")

        OwnAvatarStore(storage).remember(7, "Lia", null)

        assertEquals(OwnAvatar(7, "Lia", null), OwnAvatarStore(storage).avatar.value)
    }
}
