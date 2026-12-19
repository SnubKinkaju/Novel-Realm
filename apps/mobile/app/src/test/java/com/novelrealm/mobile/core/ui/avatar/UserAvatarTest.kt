package com.novelrealm.mobile.core.ui.avatar

import com.novelrealm.client.model.ReactorResponse
import com.novelrealm.client.model.SocialActorResponse
import com.novelrealm.mobile.core.data.discussion.chapterComment
import com.novelrealm.mobile.core.data.passage.passageComment
import com.novelrealm.mobile.core.data.review.reviewResponse
import com.novelrealm.mobile.core.designsystem.avatar.avatarInitial
import com.novelrealm.mobile.core.designsystem.avatar.avatarColorIndex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAvatarTest {

    @Test
    fun anOlderPostStillLinksToItsAuthorAndOnlyTheFlagClearsTheirIdentity() {
        val actor = Json.decodeFromString<SocialActorResponse>(
            """{"id":42,"pseudo":"Deleted account","avatarUrl":"/profile.jpg"}""",
        )

        assertEquals(AvatarIdentity(42, "Deleted account", "/profile.jpg"), actor.identity)
        assertEquals(AvatarIdentity(null, null, null, deleted = true), actor.copy(deleted = true).identity)
    }

    @Test
    fun olderCommentsReviewsAndReactionsAssumeAnActiveAuthor() {
        val reactor = ReactorResponse(avatarUrl = null, emoji = "🔥", mine = false, pseudo = "Jane",
            userId = 42, authorDeleted = true)

        assertFalse(withoutAuthorStatus(chapterComment(1).copy(authorDeleted = true)).authorDeleted)
        assertFalse(withoutAuthorStatus(passageComment(2).copy(authorDeleted = true)).authorDeleted)
        assertFalse(withoutAuthorStatus(reviewResponse(3, 42).copy(authorDeleted = true)).authorDeleted)
        assertFalse(withoutAuthorStatus(reactor).authorDeleted)
    }

    private inline fun <reified T> withoutAuthorStatus(value: T): T {
        val fields = Json.encodeToJsonElement(value).jsonObject - "authorDeleted"

        return Json.decodeFromJsonElement(JsonObject(fields))
    }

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
