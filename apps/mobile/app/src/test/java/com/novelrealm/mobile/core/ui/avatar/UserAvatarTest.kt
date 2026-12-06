package com.novelrealm.mobile.core.ui.avatar

import com.novelrealm.mobile.core.designsystem.avatar.avatarInitial
import com.novelrealm.mobile.core.designsystem.avatar.avatarColorIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAvatarTest {

    @Test
    fun theInitialIsTheFirstLetterOfThePseudoInCapitals() {
        assertEquals("C", avatarInitial("  carole"))
        assertEquals("?", avatarInitial(null))
        assertEquals("?", avatarInitial("   "))
    }

    @Test
    fun aReaderKeepsTheSameColourWhereverTheAvatarIsDrawn() {
        val byId = AvatarIdentity(userId = 42, pseudo = "Carole", avatarUrl = null)
        val renamed = byId.copy(pseudo = "Caro")
        val byPseudo = AvatarIdentity(userId = null, pseudo = "Carole", avatarUrl = null)

        assertEquals(byId.colorKey, renamed.colorKey)
        assertEquals(byPseudo.colorKey, byPseudo.copy(pseudo = "CAROLE").colorKey)
    }

    @Test
    fun theColourIndexStaysWithinThePalette() {
        val indexes = (-50L..50L).map { id -> avatarColorIndex(AvatarIdentity(id, null, null).colorKey, 8) }

        assertTrue(indexes.all { it in 0 until 8 })
        assertTrue(avatarColorIndex(Int.MIN_VALUE, 6) in 0 until 6)
    }
}
