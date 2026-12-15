package com.novelrealm.mobile.core.ui.image

import coil3.network.HttpException
import coil3.network.NetworkResponse
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

/** The data of a request that wraps the address of its image, as a cover of the library may. */
private data class WrappedCover(val url: String)

class BrokenImageLogTest {

    @Test
    fun anImageTheHostRefusedNamesTheHostAndTheStatus() {
        val refused = HttpException(NetworkResponse(403))

        val line = brokenImage("https://www.royalroadcdn.com/public/covers-full/1.webp", refused)

        assertEquals("Image of www.royalroadcdn.com failed: HTTP 403", line)
    }

    @Test
    fun anImageWhoseHostDoesNotResolveNamesTheErrorOfTheNetwork() {
        val error = UnknownHostException("Unable to resolve host \"images.novelbin.com\"")

        val line = brokenImage(WrappedCover("https://images.novelbin.com/novel/a.jpg"), error)

        assertEquals("Image of images.novelbin.com failed: $error", line)
    }
}
