// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SManga.kt and
// UpdateStrategy.kt, in the constructor form of keiyoushi/extensions-source at f8ef75b4,
// core/src/main/kotlin/keiyoushi/source/model/SManga.kt.
// Modified for Novel Realm: a novel in place of a manga, immutable, with the alternative titles of its site.
package com.novelrealm.mobile.core.data.source.novel

import kotlinx.serialization.json.JsonObject

/** The memo of a novel or a chapter that holds nothing. */
val EMPTY_MEMO = JsonObject(emptyMap())

/**
 * A novel as its source reads it. [url] is its address on the site without the domain, so that it survives a change
 * of domain. [altTitles] are the other titles the site lists: the novel page shows them and a migration searches them,
 * the server never stores them. [memo] is what the source keeps for itself between two calls.
 */
data class SNovel(
    val url: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val artist: String? = null,
    val author: String? = null,
    val status: Status = Status.UNKNOWN,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val altTitles: List<String> = emptyList(),
    val updateStrategy: UpdateStrategy = UpdateStrategy.ALWAYS_UPDATE,
    val memo: JsonObject = EMPTY_MEMO,
    val initialized: Boolean = false,
) {

    enum class Status {
        UNKNOWN,
        ONGOING,
        COMPLETED,
        LICENSED,
        PUBLISHING_FINISHED,
        CANCELLED,
        ON_HIATUS,
    }
}

/** Whether the library update checks a novel again: a finished one-shot is fetched once. */
enum class UpdateStrategy {
    ALWAYS_UPDATE,
    ONLY_FETCH_ONCE,
}
