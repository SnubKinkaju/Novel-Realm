// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: enqueueViewCount; Models.kt:
// MangaViewData.
// Modified for Novel Realm: a function of the client, the Json passed in, and without keiyoushi's Fetch tags.
package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.http.postRequest
import java.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Response
import org.jsoup.nodes.Document

private const val VIEW_DATA = "var manga = "
private const val ENABLED = "1"

private val viewJson = Json { ignoreUnknownKeys = true }

@Serializable
private class NovelViewData(
    @SerialName("enable_manga_view") val enableView: String? = null,
    @SerialName("manga_id") val novelId: String? = null,
    @SerialName("chapter_slug") val chapterSlug: String? = null,
    val nonce: String? = null,
)

/**
 * Counts a view of the novel or chapter of [document] on its site at [baseUrl], as its own page script does, when
 * the page enables it: a courtesy to the site, sent in the background, whose failure changes nothing.
 */
fun OkHttpClient.sendViewCount(document: Document, baseUrl: String, headers: Headers) {
    val data = viewDataOf(document)?.takeIf { it.enableView == ENABLED }
    val novelId = data?.novelId?.takeIf(String::isNotBlank) ?: return
    val body = FormBody.Builder()
        .add("action", "manga_views")
        .add("manga", novelId)
        .apply {
            data.chapterSlug?.let { add("chapter", it) }
            data.nonce?.takeIf(String::isNotBlank)?.let { add("nonce", it) }
        }
        .build()
    val referred = headers.newBuilder().set("Referer", document.location()).set("X-Requested-With", "XMLHttpRequest")

    newCall(postRequest("$baseUrl/wp-admin/admin-ajax.php".toHttpUrl(), referred.build(), body)).enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) = Unit

            override fun onResponse(call: Call, response: Response) = response.close()
        },
    )
}

private fun viewDataOf(document: Document): NovelViewData? {
    val script = document.selectFirst("script#wp-manga-js-extra")?.data()
        ?.substringAfter(VIEW_DATA, "")
        ?.substringBeforeLast(';')
        ?.takeIf(String::isNotBlank)

    return try {
        script?.let { viewJson.decodeFromString(NovelViewData.serializer(), it) }
    } catch (_: IllegalArgumentException) {
        null
    }
}
