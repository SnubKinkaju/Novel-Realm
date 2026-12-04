package com.novelrealm.mobile.feature.review.overview

import app.cash.turbine.test
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.client.model.UpsertReviewRequest
import com.novelrealm.mobile.core.data.review.FakeReviewApi
import com.novelrealm.mobile.core.data.review.ReviewRepository
import com.novelrealm.mobile.core.data.review.reviewPage
import com.novelrealm.mobile.core.data.review.reviewResponse
import com.novelrealm.mobile.core.data.review.reviewSummaryResponse
import com.novelrealm.mobile.testing.MainDispatcherRule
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
import java.net.HttpURLConnection.HTTP_NOT_FOUND

private const val NOVEL_ID = 1L
private const val USER_ID = 7L
private const val RATING = 4

private val FirstPage = (1L..2L).map { reviewResponse(id = it, userId = it + 100) }
private val SecondPage = listOf(reviewResponse(id = 3L, userId = 103L))

class ReviewsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var mine: ReviewResponse? = null
    private var upserted: UpsertReviewRequest? = null
    private val requestedPages = mutableListOf<Int>()

    /** Two pages of reviews, and the user's own review once there is one. */
    private val reviewApi = FakeReviewApi().apply {
        onList = { page ->
            requestedPages += page
            reviewPage(reviews = if (page == 0) FirstPage else SecondPage, number = page, pages = 2)
        }

        onSummary = { reviewSummaryResponse(count = 3) }
        onMyReview = { mine ?: throw HttpException(Response.error<Any>(HTTP_NOT_FOUND, "".toResponseBody())) }
        onUpsert = { body ->
            upserted = body
            reviewResponse(id = 9L, userId = USER_ID, rating = body.rating, body = body.body).also { mine = it }
        }

        onDeleteMine = { mine = null }
    }

    private fun viewModel() = ReviewsViewModel(NOVEL_ID, ReviewRepository(reviewApi))

    @Test
    fun loadShowsTheFirstPageAndAnEmptyFormWhileTheUserHasNoReview() = runTest {
        viewModel().uiState.test {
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
        mine = reviewResponse(id = 9L, userId = USER_ID, rating = RATING, body = "Superbe")

        val form = viewModel().uiState.value.myReviewForm

        assertEquals(MyReviewForm(rating = RATING, body = "Superbe", published = true, canSave = true), form)
    }

    @Test
    fun loadMoreAppendsTheNextPageUntilTheLast() = runTest {
        val viewModel = viewModel()

        viewModel.onAction(ReviewsAction.LoadMore)
        viewModel.onAction(ReviewsAction.LoadMore)

        assertEquals(FirstPage + SecondPage, viewModel.uiState.value.reviews)
        assertTrue(viewModel.uiState.value.endReached)
        assertEquals(listOf(0, 1), requestedPages)
    }

    @Test
    fun savingSendsTheTrimmedCommentAndPublishesTheReview() = runTest {
        val viewModel = viewModel()

        viewModel.onAction(ReviewsAction.Rate(RATING))
        viewModel.onAction(ReviewsAction.ChangeBody("   "))
        viewModel.onAction(ReviewsAction.Save)

        assertEquals(UpsertReviewRequest(rating = RATING, body = null), upserted)
        assertTrue(viewModel.uiState.value.myReviewForm.published)
    }

    @Test
    fun noRatingSavesNothing() = runTest {
        val viewModel = viewModel()

        viewModel.onAction(ReviewsAction.Save)

        assertNull(upserted)
    }

    @Test
    fun deletingEmptiesTheForm() = runTest {
        mine = reviewResponse(id = 9L, userId = USER_ID, rating = RATING, body = "Superbe")

        val viewModel = viewModel()

        viewModel.onAction(ReviewsAction.Delete)

        val emptyForm = MyReviewForm(rating = 0, body = "", published = false, canSave = false)
        assertEquals(emptyForm, viewModel.uiState.value.myReviewForm)
    }
}
