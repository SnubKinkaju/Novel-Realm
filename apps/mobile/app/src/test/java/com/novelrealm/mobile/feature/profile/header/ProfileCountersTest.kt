package com.novelrealm.mobile.feature.profile.header

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileCountersTest {
    @Test
    fun theLineNamesTwoFollowersAndCountsTheOthersTheViewerFollows() {
        assertEquals(UiText.Resource(R.string.profile_known_followers_single, listOf("Lea")),
            knownLine(listOf("Lea"), 1))
        assertEquals(UiText.Resource(R.string.profile_known_followers_pair, listOf("Lea", "Marc")),
            knownLine(listOf("Lea", "Marc"), 2))
        assertEquals(UiText.Plural(R.plurals.profile_known_followers_with_others, 1, listOf("Lea, Marc", 1)),
            knownLine(listOf("Lea", "Marc", "Ilyas"), 3))
        assertEquals(UiText.Plural(R.plurals.profile_known_followers_with_others, 5, listOf("Lea, Marc", 5)),
            knownLine(listOf("Lea", "Marc", "Ilyas"), 7))
    }
}
