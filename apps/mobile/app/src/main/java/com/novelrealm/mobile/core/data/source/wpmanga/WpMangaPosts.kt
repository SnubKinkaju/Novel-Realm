// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: Document.mangaId and postUrl.
// Modified for Novel Realm: top-level functions, the post id of a novel rather than of a manga.
package com.novelrealm.mobile.core.data.source.wpmanga

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document

/**
 * The WordPress post id of the novel of [document], the page of a novel or of one of its chapters: the first of the
 * places WP Manga writes it in, or null when none holds it.
 */
fun postIdOf(document: Document): String? = sequenceOf(
    { document.selectFirst("[id^=manga-chapters-holder]")?.attr("data-id") },
    { document.selectFirst("input.rating-post-id")?.attr("value") },
    { document.selectFirst("a[data-post]")?.attr("data-post") },
    { document.selectFirst("link[rel=shortlink]")?.attr("abs:href")?.toHttpUrlOrNull()?.queryParameter("p") },
    { document.selectFirst("#manga-reading-nav-head[data-id]")?.attr("data-id") },
).mapNotNull { it()?.takeIf(String::isNotBlank) }.firstOrNull()

/** The address WordPress redirects to the page of the novel [postId], whatever its path became. */
fun postUrl(baseUrl: String, postId: String): HttpUrl = "$baseUrl/".toHttpUrl().newBuilder()
    .addQueryParameter("post_type", "wp-manga")
    .addQueryParameter("p", postId)
    .build()
