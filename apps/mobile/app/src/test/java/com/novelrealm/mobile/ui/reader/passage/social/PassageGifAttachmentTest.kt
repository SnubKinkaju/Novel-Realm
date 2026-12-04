package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.api.discussion.FakeGifApi
import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Gif = GifDto(
    id = "wave",
    url = "https://gifs.example.org/wave.gif",
    previewUrl = "https://gifs.example.org/wave.png",
)

@OptIn(ExperimentalCoroutinesApi::class)
class PassageGifAttachmentTest {

    private val state = MutableStateFlow(PassageSocialUiState())

    @Test
    fun theGifButtonShowsOnlyWhenTheServerOffersGifs() = runTest {
        PassageGifAttachment(state, backgroundScope, GifRepository(gifApi(available = true)))
        runCurrent()
        assertTrue(state.value.gifAvailable)

        state.value = PassageSocialUiState()
        PassageGifAttachment(state, backgroundScope, GifRepository(gifApi(available = false)))
        runCurrent()
        assertFalse(state.value.gifAvailable)
    }

    @Test
    fun attachingAGifClosesThePickerAndRemovingItDetachesIt() = runTest {
        val attachment = PassageGifAttachment(state, backgroundScope, GifRepository(gifApi(available = true)))

        attachment.openPicker()
        assertTrue(state.value.gifPickerOpen)

        attachment.attach(Gif)
        assertEquals(Gif, state.value.attachedGif)
        assertFalse(state.value.gifPickerOpen)

        attachment.remove()
        assertNull(state.value.attachedGif)
    }

    private fun gifApi(available: Boolean) = FakeGifApi().apply { onAvailability = { GifAvailabilityDto(available) } }
}
