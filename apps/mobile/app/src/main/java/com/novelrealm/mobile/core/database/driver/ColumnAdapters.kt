// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/DatabaseAdapter.kt and the database of
// data/src/main/java/tachiyomi/data/DatabaseBindings.kt.
// Modified for Novel Realm: the memo encoded here rather than by core/common, no Int adapter since the position moved
// to its own table, and the database built by a function rather than provided by Metro.
package com.novelrealm.mobile.core.database.driver

import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import com.novelrealm.mobile.core.data.source.novel.UpdateStrategy
import com.novelrealm.mobile.core.database.Chapter
import com.novelrealm.mobile.core.database.Database
import com.novelrealm.mobile.core.database.History
import com.novelrealm.mobile.core.database.Novel
import com.novelrealm.mobile.core.database.Novel_link
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private const val LIST_OF_STRINGS_SEPARATOR = ", "

object InstantColumnAdapter : ColumnAdapter<Instant, Long> {
    override fun decode(databaseValue: Long): Instant = Instant.fromEpochMilliseconds(databaseValue)

    override fun encode(value: Instant): Long = value.toEpochMilliseconds()
}

object StringListColumnAdapter : ColumnAdapter<List<String>, String> {
    override fun decode(databaseValue: String): List<String> =
        if (databaseValue.isEmpty()) emptyList() else databaseValue.split(LIST_OF_STRINGS_SEPARATOR)

    override fun encode(value: List<String>): String = value.joinToString(separator = LIST_OF_STRINGS_SEPARATOR)
}

object UpdateStrategyColumnAdapter : ColumnAdapter<UpdateStrategy, Long> {
    override fun decode(databaseValue: Long): UpdateStrategy =
        UpdateStrategy.entries.getOrElse(databaseValue.toInt()) { UpdateStrategy.ALWAYS_UPDATE }

    override fun encode(value: UpdateStrategy): Long = value.ordinal.toLong()
}

object MemoColumnAdapter : ColumnAdapter<JsonObject, ByteArray> {
    override fun decode(databaseValue: ByteArray): JsonObject = Json.decodeFromString(databaseValue.decodeToString())

    override fun encode(value: JsonObject): ByteArray = value.toString().encodeToByteArray()
}

/** The database of a profile over [driver], each column of a Kotlin type with its adapter. */
fun databaseOf(driver: SqlDriver): Database = Database(
    driver = driver,
    chapterAdapter = Chapter.Adapter(
        remote_date_uploadAdapter = InstantColumnAdapter,
        remote_memoAdapter = MemoColumnAdapter,
        user_finished_atAdapter = InstantColumnAdapter,
        state_date_fetchAdapter = InstantColumnAdapter,
        state_removed_atAdapter = InstantColumnAdapter,
    ),
    historyAdapter = History.Adapter(read_atAdapter = InstantColumnAdapter),
    novelAdapter = Novel.Adapter(
        remote_genreAdapter = StringListColumnAdapter,
        remote_alt_titlesAdapter = StringListColumnAdapter,
        remote_update_strategyAdapter = UpdateStrategyColumnAdapter,
        remote_memoAdapter = MemoColumnAdapter,
        user_favorite_atAdapter = InstantColumnAdapter,
        state_chapter_last_updateAdapter = InstantColumnAdapter,
        state_chapter_next_updateAdapter = InstantColumnAdapter,
        state_chapter_list_complete_atAdapter = InstantColumnAdapter,
        state_cover_last_modifiedAdapter = InstantColumnAdapter,
        state_last_opened_atAdapter = InstantColumnAdapter,
    ),
    novel_linkAdapter = Novel_link.Adapter(server_figures_atAdapter = InstantColumnAdapter),
)
