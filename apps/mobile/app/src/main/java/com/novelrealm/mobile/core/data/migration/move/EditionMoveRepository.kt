// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt.
// Modified for Novel Realm: the library and the reading live on the server, so the new novel is reported to it as a
// sheet first, and the server moves the entry, its shelves and the chapters paired by number in one operation; the
// downloads, positions and history the device keeps stay with the old novel.
package com.novelrealm.mobile.core.data.migration.move

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterPairRequest
import com.novelrealm.client.model.LibraryEditionMoveRequest
import com.novelrealm.client.model.LibraryEditionMoveResponse
import com.novelrealm.mobile.core.data.migration.search.Candidate
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SheetReporter
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.safeApiCall

/** Mihon's options of one move: the data carried, and whether the old entry stays, as a copy. */
data class MoveOptions(val flags: Set<MigrationFlag>, val keepOld: Boolean)

/** How a move ended. */
sealed interface EditionMove {

    data class Moved(val entry: LibraryEditionMoveResponse) : EditionMove

    /** The server keeps no sheet of the new novel, so no edition of it can be followed yet. */
    data object Unreported : EditionMove

    data class Failed(val error: ApiResult.Error) : EditionMove
}

/**
 * Mihon's migration of one novel: the new novel is reported with its chapters, the chapters the member opened or
 * bookmarked are paired with those of the new edition by number, and the server moves the entry there. [known] learns
 * the page reported, as a report from the novel's page teaches the browse that asked about it before.
 */
class EditionMoveRepository(
    private val editions: LibraryEditionRepository,
    private val sources: SourceNovelRepository,
    private val reporter: SheetReporter,
    private val chapterApi: ChapterApi,
    private val known: (SourcePage, ReportedSheet) -> Unit,
) {

    suspend fun move(novelId: Long, target: Candidate, options: MoveOptions): EditionMove {
        val (sheet, listed) = report(target) ?: return EditionMove.Unreported
        val carried = MigrationFlag.Chapters in options.flags
        val map = if (carried) chapterMapFor(novelId, sheet.editionId, listed) else ApiResult.Success(emptyList())
        val moved = when (map) {
            is ApiResult.Error -> map
            is ApiResult.Success -> editions.move(novelId, LibraryEditionMoveRequest(chapterMap = map.data,
                toEditionId = sheet.editionId, readChapters = carried,
                categories = MigrationFlag.Categories in options.flags, keepOldEntry = options.keepOld))
        }

        return when (moved) {
            is ApiResult.Success -> EditionMove.Moved(moved.data)
            is ApiResult.Error -> EditionMove.Failed(moved)
        }
    }

    /** Reports [target] with its chapters, read from its source when the search brought none; null when unreported. */
    private suspend fun report(target: Candidate): Pair<ReportedSheet, List<SChapter>>? {
        val source = sources.source(target.sourceId) ?: return null
        val listed = target.chapters.ifEmpty { sources.chapters(source, target.novel).getOrDefault(emptyList()) }

        val reported = sources.sheet(source, target.novel, listed)?.let { reporter.report(it) }

        reported?.let { known(SourcePage(target.sourceId, target.novel.url), it) }

        return reported?.let { it to listed }
    }

    /** The chapters read in the old edition of [novelId], paired with those of [editionId] the server now holds. */
    private suspend fun chapterMapFor(novelId: Long, editionId: Long, listed: List<SChapter>):
        ApiResult<List<ChapterPairRequest>> {
        val reading = editions.reading(novelId)
        val held = safeApiCall { chapterApi.findAllByEdition(editionId) }

        return when {
            reading is ApiResult.Error -> reading
            held is ApiResult.Error -> held
            else -> ApiResult.Success(chapterMap(reading.dataOrNull()?.chapters.orEmpty(),
                targetChapters(held.dataOrNull().orEmpty(), listed)))
        }
    }
}
