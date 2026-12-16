// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/model/MangaUpdate.kt and
// MangaRemoteUpdate.kt.
// Modified for Novel Realm: manga renamed novel; no reader flags; the migration record, the custom cover, the time the
// site list last completed and the time the novel screen last closed; the alternative titles in the site's update.
package com.novelrealm.mobile.core.data.novel

import com.novelrealm.mobile.core.data.source.novel.UpdateStrategy
import com.novelrealm.mobile.core.database.write.PartialUpdate
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/**
 * A change of a novel's own columns. The member's ([favoriteAt], [notes], [chapterFlags], [movedTo], [customCover])
 * are stamped and sent to the sync; the others are this device's bookkeeping.
 */
class NovelUpdate(val id: Long, block: NovelUpdate.() -> Unit) : PartialUpdate() {
    var favoriteAt: Instant? by field(null)
    var notes: String? by field(null)
    var chapterFlags: Long? by field(null)
    var movedTo: NovelMove? by field(null)
    var customCover: String? by field(null)
    var lastUpdate: Instant? by field(null)
    var nextUpdate: Instant? by field(null)
    var fetchInterval: Int? by field(null)
    var coverLastModified: Instant? by field(null)
    var chapterListCompleteAt: Instant? by field(null)
    var lastOpenedAt: Instant? by field(null)

    init {
        block()
    }

    internal val setsMemberState: Boolean
        get() = isSet(::favoriteAt) || isSet(::notes) || isSet(::chapterFlags) || isSet(::movedTo) ||
            isSet(::customCover)

    internal val setsDeviceState: Boolean
        get() = isSet(::lastUpdate) || isSet(::nextUpdate) || isSet(::fetchInterval) || isSet(::coverLastModified) ||
            isSet(::chapterListCompleteAt) || isSet(::lastOpenedAt)
}

/** What a site said of a novel when its details were fetched again. */
data class NovelRemoteUpdate(
    val id: Long,
    val title: String?,
    val author: String?,
    val artist: String?,
    val description: String?,
    val genre: List<String>?,
    val altTitles: List<String>?,
    val status: Long,
    val thumbnailUrl: String?,
    val updateStrategy: UpdateStrategy,
    val memo: JsonObject,
    val initialized: Boolean,
    val coverLastModified: Instant?,
)
