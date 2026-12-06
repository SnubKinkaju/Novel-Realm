package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.GifFavoriteApi
import com.novelrealm.client.model.GifFavoriteImportRequest
import com.novelrealm.client.model.GifFavoriteRequest
import com.novelrealm.client.model.GifFavoriteResponse
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

private const val ADDED_AT = "2026-12-06T10:00:00Z"

/**
 * A [GifFavoriteApi] that keeps the favourites of each member in memory, the most recent first, as the server does:
 * [member] names the one signed in. [offline] makes every call fail without an answer, and [refusal] makes the writes
 * fail with that status. [calls] records what reached it.
 */
class FakeGifFavoriteApi : GifFavoriteApi {

    val favorites = mutableMapOf<String, MutableList<GifFavoriteResponse>>()
    val calls = mutableListOf<String>()
    var member = ""
    var offline = false
    var refusal: Int? = null

    private val mine: MutableList<GifFavoriteResponse> get() = favorites.getOrPut(member) { mutableListOf() }

    override suspend fun list(): List<GifFavoriteResponse> = answer("list") { mine.toList() }

    override suspend fun add(gifId: String, gifFavoriteRequest: GifFavoriteRequest): GifFavoriteResponse =
        write("add $gifId") {
            val held = mine.firstOrNull { it.id == gifId }

            held ?: gifFavoriteRequest.toResponse().also { mine.add(0, it) }
        }

    override suspend fun remove(gifId: String) = write("remove $gifId") { mine.removeAll { it.id == gifId }; Unit }

    override suspend fun importAll(gifFavoriteImportRequest: GifFavoriteImportRequest): List<GifFavoriteResponse> =
        write("import ${gifFavoriteImportRequest.gifs.joinToString(",") { it.id }}") {
            val added = gifFavoriteImportRequest.gifs.filter { gif -> mine.none { it.id == gif.id } }

            mine.addAll(0, added.map { it.toResponse() })
            mine.toList()
        }

    private fun <T> write(call: String, block: () -> T): T = answer(call) {
        refusal?.let { throw HttpException(Response.error<Unit>(it, """{"message":"Refusé"}"""
            .toResponseBody("application/json".toMediaType()))) }

        block()
    }

    private fun <T> answer(call: String, block: () -> T): T {
        if (offline) throw IOException("offline")

        calls += call

        return block()
    }
}

fun gifFavorite(id: String): GifFavoriteResponse = GifFavoriteResponse(addedAt = ADDED_AT, height = 0, id = id,
    previewUrl = "", title = null, url = "https://gif/$id.gif", width = 0)

private fun GifFavoriteRequest.toResponse(): GifFavoriteResponse = GifFavoriteResponse(addedAt = ADDED_AT,
    height = height, id = id, previewUrl = previewUrl, title = title, url = url, width = width)
