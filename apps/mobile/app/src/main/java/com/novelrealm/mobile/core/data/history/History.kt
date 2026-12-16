// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/history/model/History.kt,
// HistoryUpdate.kt, HistoryWithRelations.kt and data/src/main/java/tachiyomi/data/history/HistoryMapper.kt.
// Modified for Novel Realm: manga renamed novel; the reading time in milliseconds as a Long; the cover data is a
// NovelCover; a cleared reading has no time.
package com.novelrealm.mobile.core.data.history

import com.novelrealm.mobile.core.data.novel.NovelCover
import com.novelrealm.mobile.core.database.GetHistory
import kotlin.time.Instant
import com.novelrealm.mobile.core.database.History as HistoryRow

data class History(val id: Long, val chapterId: Long, val readAt: Instant?, val readDuration: Long)

/** A reading session that ended: when, and how long it lasted, in milliseconds. */
data class HistoryUpdate(val chapterId: Long, val readAt: Instant, val sessionReadDuration: Long)

data class HistoryWithRelations(
    val id: Long,
    val chapterId: Long,
    val novelId: Long,
    val title: String,
    val chapterNumber: Double,
    val readAt: Instant,
    val readDuration: Long,
    val coverData: NovelCover,
)

internal fun HistoryRow.toHistory(): History = History(id, chapter_id, read_at, read_duration)

internal fun GetHistory.toHistoryWithRelations(): HistoryWithRelations = HistoryWithRelations(
    id = id,
    chapterId = chapterId,
    novelId = novelId,
    title = title,
    chapterNumber = chapterNumber,
    readAt = readAt,
    readDuration = readDuration,
    coverData = NovelCover(novelId, sourceId, favorite, thumbnailUrl, coverLastModified, customCover),
)
