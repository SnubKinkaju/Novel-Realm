package com.novelrealm.mobile.ui.reviews

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.discussion.FakeReviewApi
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewSummaryDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpsertReviewRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.discussion.ReviewRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

private const val NOVEL_ID = 1L
private const val USER_ID = 7L
private const val RATING = 4

private val FirstPage = (1L..2L).map { ReviewDto(id = it, userId = it + 100) }
private val SecondPage = listOf(ReviewDto(id = 3L, userId = 103L))

class ReviewsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var mine: ReviewDto? = null
    private var upserted: UpsertReviewRequestDto? = null
    private val requestedPages = mutableListOf<Int>()

    /** Two pages of reviews, and the user's own review once there is one. */
    private val reviewApi = FakeReviewApi().apply {
        onGetReviews = { page ->
            requestedPages += page
            PageDto(content = if (page == 0) FirstPage else SecondPage, page = page, totalPages = 2)
        }

        onGetSummary = { ReviewSummaryDto(count = 3) }
        onGetMyReview = { mine ?: throw HttpException(Response.error<Any>(HTTP_NOT_FOUND, "".toResponseBody())) }
        onUpsert = { body ->
            upserted = body
            ReviewDto(id = 9L, userId = USER_ID, rating = body.rating, body = body.body).also { mine = it }
        }

        onDeleteMine = { mine = null }
    }

    private fun viewModel() = ReviewsViewModel(NOVEL_ID, ReviewRepository(reviewApi))

    @Test
    fun loadShowsTheFirstPageAndAnEmptyFormWhileTheUserHasNoReview() = runTest {
        viewModel().state.test {
            val loaded = awaitItem()

            assertFalse(loaded.isLoading)
            assertEquals(FirstPage, loaded.reviews)
            assertNull(loaded.myReview)
            assertEquals(MyReviewForm(rating = 0, body = "", published = false, canSave = false), loaded.myReviewForm)
            assertFalse(loaded.endReached)
        }
    }

    @Test
    fun theUserReviewFillsTheForm() = runTest {
        mine = ReviewDto(id = 9L, userId = USER_ID, rating = RATING, body = "Superbe")

        val form = viewModel().state.value.myReviewForm

        assertEquals(MyReviewForm(rating = RATING, body = "Superbe", published = true, canSave = true), form)
    }

    @Test
    fun loadMoreAppendsTheNextPageUntilTheLast() = runTest {
        val viewModel = viewModel()

        viewModel.loadMore()
        viewModel.loadMore()

        assertEquals(FirstPage + SecondPage, viewModel.state.value.reviews)
        assertTrue(viewModel.state.value.endReached)
        assertEquals(listOf(0, 1), requestedPages)
    }

    @Test
    fun savingSendsTheTrimmedCommentAndPublishesTheReview() = runTest {
        val viewModel = viewModel()

        viewModel.setMyRating(RATING)
        viewModel.setMyBody("   ")
        viewModel.saveMyReview()

        assertEquals(UpsertReviewRequestDto(rating = RATING, body = null), upserted)
        assertTrue(viewModel.state.value.myReviewForm.published)
    }

    @Test
    fun noRatingSavesNothing() = runTest {
        val viewModel = viewModel()

        viewModel.saveMyReview()

        assertNull(upserted)
    }

    @Test
    fun deletingEmptiesTheForm() = runTest {
        mine = ReviewDto(id = 9L, userId = USER_ID, rating = RATING, body = "Superbe")

        val viewModel = viewModel()

        viewModel.deleteMyReview()

        val emptyForm = MyReviewForm(rating = 0, body = "", published = false, canSave = false)
        assertEquals(emptyForm, viewModel.state.value.myReviewForm)
    }
}
