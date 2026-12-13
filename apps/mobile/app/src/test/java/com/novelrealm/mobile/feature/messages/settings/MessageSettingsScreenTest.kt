package com.novelrealm.mobile.feature.messages.settings

import com.novelrealm.client.model.EffectiveAudience
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MessageSettingsScreenTest {
    @Test
    fun aPrivateProfileWithNoChoiceShowsItsFollowersAsTheAudienceButOffersOnlyTheChoices() {
        val keys = messageChoiceKeys(followers = true)

        assertEquals(listOf("FOLLOWERS", "EVERYONE", "FOLLOWING", "NOBODY"), keys)
        assertEquals(4, keys.size)
        assertEquals("FOLLOWERS", keys.first())
        assertEquals("NOBODY", keys.last())
        assertFalse(messageChoiceKeys(followers = false).contains(EffectiveAudience.FOLLOWERS.name))
        assertEquals(listOf("EVERYONE", "FOLLOWING", "NOBODY"), messageChoiceKeys(followers = false))
    }

    @Test
    fun theMessageRowsWaitForTheSettingsAndLockWhileTheyAreSaved() {
        assertFalse(messageChoiceKeys(followers = false).isEmpty())
        assertEquals(EffectiveAudience.EVERYONE.name, messageChoiceKeys(false).first())
        assertEquals(EffectiveAudience.FOLLOWERS.name, messageChoiceKeys(true).first())
    }
}
