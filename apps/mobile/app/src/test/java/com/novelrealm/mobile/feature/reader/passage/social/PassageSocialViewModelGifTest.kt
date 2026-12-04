package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.discussion.gif
import com.novelrealm.mobile.core.data.live.chapterLiveRepository
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val Gif =
    gif(id = "wave", url = "https://gifs.example.org/wave.gif").copy(previewUrl = "https://gifs.example.org/wave.png")

class PassageSocialViewModelGifTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun theGifButtonShowsOnlyWhenTheServerOffersGifs() = runTest {
        assertTrue(viewModel(gifsAvailable = true).uiState.value.gifAvailable)
        assertFalse(viewModel(gifsAvailable = false).uiState.value.gifAvailable)
    }

    @Test
    fun attachingAGifClosesThePickerAndRemovingItDetachesIt() = runTest {
        val viewModel = viewModel(gifsAvailable = true)

        viewModel.onAction(PassageSocialAction.OpenGifPicker)
        assertTrue(viewModel.uiState.value.gifPickerOpen)

        viewModel.onAction(PassageSocialAction.AttachGif(Gif))
        assertEquals(Gif, viewModel.uiState.value.attachedGif)
        assertFalse(viewModel.uiState.value.gifPickerOpen)

        viewModel.onAction(PassageSocialAction.RemoveGif)
        assertNull(viewModel.uiState.value.attachedGif)
    }

    private fun viewModel(gifsAvailable: Boolean) = PassageSocialViewModel(
        chapterId = 0,
        passageRepository = PassageRepository(FakePassageActivityApi(), FakePassageCommentApi()),
        userRepository = userRepository(FakeProfileApi().apply { onMe = { throw IOException("offline") } }),
        gifRepository = GifRepository(
            FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(gifsAvailable) } },
        ),
        chapterLiveRepository = chapterLiveRepository(),
    )
}
