package com.novelrealm.mobile.core.data.carddesign

import com.novelrealm.client.model.QuoteCardDesign
import com.novelrealm.client.model.QuoteCardResponse
import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardPicture
import com.novelrealm.mobile.core.data.quotecard.CardPush
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Test

private val VOILE = QuoteCard(CardLook(CardTemplateId.VOILE))
private val PAGE = QuoteCard(CardLook(CardTemplateId.PAGE))

class CardDesignRepositoryTest {
    private val sent = mutableListOf<String>()
    private val answers = mutableMapOf<Long, ApiResult.Error>()
    private var archive = CardArchive(cards = mapOf("quote/1" to VOILE, "quote/2" to PAGE, "passage/x" to PAGE))

    private val server = object : CardDesignServer {
        override suspend fun saveCard(quoteId: Long, design: QuoteCardDesign): ApiResult<QuoteCardResponse> {
            sent += "design/$quoteId"

            return answers[quoteId] ?: ApiResult.Success(QuoteCardResponse(design = design, photoUrl = null,
                updatedAt = "2026-12-06T10:00:00Z"))
        }

        override suspend fun uploadCardPhoto(quoteId: Long, jpeg: ByteArray): ApiResult<QuoteCardResponse> {
            sent += "photo/$quoteId"

            return ApiResult.Success(QuoteCardResponse(design = VOILE.toDesign(), photoUrl = "/uploads/p.jpg",
                updatedAt = "2026-12-06T10:00:00Z"))
        }
    }

    private val device = object : CardDesignDevice {
        override suspend fun archive() = archive

        override suspend fun pushed(key: String, push: CardPush) {
            archive = archive.copy(pushed = archive.pushed + (key to push))
        }

        override suspend fun photo(id: String) = byteArrayOf(1, 2, 3)
    }

    private val sync = CardDesignRepository(server, device, CoroutineScope(UnconfinedTestDispatcher()))

    @Test
    fun onlyTheCardsOfQuotesTheServerLacksAreSent() = runBlocking {
        sync.backfill()
        sync.backfill()
        sync.push(2, PAGE.copy(ratio = VOILE.ratio))

        assertEquals(listOf("design/1", "design/2"), sent)

        sync.push(2, VOILE)

        assertEquals("design/2", sent.last())
        assertEquals(3, sent.size)
    }

    @Test
    fun theCardsOfAnAccountSigningInAfterAnotherAreSentToo() = runBlocking {
        val signedIn = MutableStateFlow(true)

        sync.start(signedIn)
        signedIn.value = false
        archive = CardArchive(cards = mapOf("quote/3" to PAGE))
        signedIn.value = true

        assertEquals(listOf("design/1", "design/2", "design/3"), sent)
    }

    @Test
    fun aLostConnectionStopsTheSendingAndARefusalDoesNot() = runBlocking {
        answers[1] = ApiResult.Error(null, "offline")
        sync.backfill()

        assertEquals(listOf("design/1"), sent)

        answers[1] = ApiResult.Error(400, "Carte invalide.")
        sync.backfill()
        sync.backfill()

        assertEquals(listOf("design/1", "design/1", "design/2"), sent)
    }

    @Test
    fun anAnswerThatDoesNotDecodeMeansTheServerHasTheCard() = runBlocking {
        answers[1] = ApiResult.Error(null, "older contract", ApiErrorKind.Decode)
        sync.backfill()
        sync.backfill()

        assertEquals(listOf("design/1", "design/2"), sent)
    }

    @Test
    fun aDesignWhoseAnswerDoesNotDecodeStillSendsItsPhoto() = runBlocking {
        val onPhoto = VOILE.copy(picture = CardPicture(PictureSource.PHOTO, photo = "photo-1"))
        answers[1] = ApiResult.Error(null, "older contract", ApiErrorKind.Decode)

        sync.push(1, onPhoto)
        sync.push(1, onPhoto)

        assertEquals(listOf("design/1", "photo/1"), sent)
        assertEquals("photo-1", archive.pushed["quote/1"]?.photo)
    }

    @Test
    fun thePhotoIsSentOnceWithItsCard() = runBlocking {
        val onPhoto = VOILE.copy(picture = CardPicture(PictureSource.PHOTO, photo = "photo-1"))

        sync.push(1, onPhoto)
        sync.push(1, onPhoto.copy(ratio = PAGE.ratio, look = PAGE.look))

        assertEquals(listOf("design/1", "photo/1", "design/1"), sent)
    }
}
