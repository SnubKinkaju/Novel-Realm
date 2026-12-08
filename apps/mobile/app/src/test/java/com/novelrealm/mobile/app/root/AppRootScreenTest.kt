package com.novelrealm.mobile.app.root

import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppRootScreenTest {
    @Test
    fun onlyMemberAndPostLinksWithAPositiveIdResolve() {
        assertEquals(PublicProfileRoute(4), socialDestination("novelrealm://members/4"))
        assertEquals(PostRoute(9), socialDestination("novelrealm://posts/9?revealed=true"))
        assertNull(socialDestination("novelrealm://posts/-1"))
        assertNull(socialDestination("novelrealm://posts/1/2"))
        assertNull(socialDestination("https://members/4"))
        assertNull(socialDestination("novelrealm://someone@posts/9"))
    }
}
