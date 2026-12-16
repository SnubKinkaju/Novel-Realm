package com.novelrealm.mobile.core.data.synccover

import com.novelrealm.client.api.SyncCoverApi
import com.novelrealm.mobile.core.data.cover.CoverCache
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.novel
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response

private val IMAGE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 4, 2)
private val ARRIVED = Instant.fromEpochMilliseconds(1_900_000_000_000)

private object ArrivalClock : Clock {
    override fun now(): Instant = ARRIVED
}

/** The server's covers of one member: what was uploaded, by hash. */
private class FakeCoverApi : SyncCoverApi {
    val stored = mutableMapOf<String, ByteArray>()

    override suspend fun download(sha256: String): ResponseBody =
        stored[sha256]?.toResponseBody("image/jpeg".toMediaType())
            ?: throw HttpException(Response.error<Unit>(404, ByteArray(0).toResponseBody()))

    override suspend fun upload(sha256: String, image: MultipartBody.Part) {
        stored[sha256] = Buffer().also { image.body.writeTo(it) }.readByteArray()
    }
}

/** The images of the custom covers between the devices of a member (decision D12 B). */
class CoverTransferTest {

    private val io = UnconfinedTestDispatcher()

    @get:Rule
    val folder = TemporaryFolder()

    private val api = FakeCoverApi()

    @Test
    fun aCoverChosenOnOneDeviceIsDrawnOnTheOtherOnceItsImageArrives() = runTest {
        val phone = CustomCovers(CoverCache { folder.newFolder("phone") })
        val tablet = CustomCovers(CoverCache { folder.newFolder("tablet") })
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val sha256 = phone.store(IMAGE)

        CoverTransfer(api, phone, fixture.handler, io).upload()
        NovelRepository(fixture.handler).update(NovelUpdate(novel.id) { customCover = sha256 })
        CoverTransfer(api, tablet, fixture.handler, io, ArrivalClock).downloadMissing()

        assertEquals(emptyList<String>(), phone.pending())
        assertArrayEquals(IMAGE, checkNotNull(tablet.file(sha256)).readBytes())
        assertEquals(ARRIVED, NovelRepository(fixture.handler).getNovelById(novel.id).coverLastModified)
    }

    @Test
    fun anImageTheServerDoesNotHoldYetComesAtTheNextSync() = runTest {
        val tablet = CustomCovers(CoverCache { folder.newFolder("tablet") })
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val sha256 = CustomCovers.sha256Of(IMAGE)
        val transfer = CoverTransfer(api, tablet, fixture.handler, io, ArrivalClock)

        NovelRepository(fixture.handler).update(NovelUpdate(novel.id) { customCover = sha256 })
        transfer.downloadMissing()

        assertEquals(null, tablet.file(sha256))

        api.stored[sha256] = IMAGE
        transfer.downloadMissing()

        assertArrayEquals(IMAGE, checkNotNull(tablet.file(sha256)).readBytes())
    }
}
