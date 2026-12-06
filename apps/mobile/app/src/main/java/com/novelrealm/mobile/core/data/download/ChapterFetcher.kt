package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import okio.BufferedSource
import java.io.IOException

private const val SEGMENT_BYTES = 8 * 1024L
private const val COMPLETE = 100
private const val FAILED_DOWNLOAD = "Le chapitre n’a pas pu être téléchargé."

/**
 * Reads a chapter from `GET /api/chapters/{id}` as the API returns it, a segment at a time, so that the queue shows its
 * progress when the server gives its length. The call stops when its coroutine is cancelled.
 */
class ChapterFetcher(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun fetch(chapterId: Long, onProgress: (Int) -> Unit): ApiResult<ChapterDetailResponse> =
        runInterruptible(ioDispatcher) {
            try {
                request(baseUrl.newBuilder().addPathSegments("api/chapters/$chapterId").build(), onProgress)
            } catch (error: IOException) {
                ApiResult.Error(null, error.message ?: FAILED_DOWNLOAD)
            } catch (_: SerializationException) {
                ApiResult.Error(DECODING_FAILED, FAILED_DOWNLOAD)
            }
        }

    private fun request(url: HttpUrl, onProgress: (Int) -> Unit): ApiResult<ChapterDetailResponse> =
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            val body = response.body

            if (!response.isSuccessful || body == null) return ApiResult.Error(response.code, FAILED_DOWNLOAD)

            val text = read(body.source(), body.contentLength(), onProgress)

            ApiResult.Success(json.decodeFromString(ChapterDetailResponse.serializer(), text))
        }

    private fun read(source: BufferedSource, length: Long, onProgress: (Int) -> Unit): String {
        val buffer = Buffer()
        var read = source.read(buffer, SEGMENT_BYTES)

        while (read >= 0) {
            if (length > 0) onProgress((buffer.size * COMPLETE / length).toInt())
            read = source.read(buffer, SEGMENT_BYTES)
        }

        return buffer.readUtf8()
    }

    companion object {
        /** A body the app cannot read counts as a failure of the server, which a retry may not fix. */
        const val DECODING_FAILED = 422
    }
}
