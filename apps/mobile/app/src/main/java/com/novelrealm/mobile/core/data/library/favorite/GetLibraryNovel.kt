// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/interactor/GetLibraryManga.kt.
// Modified for Novel Realm: manga renamed novel; a failure other than the retried one propagates to the screen rather
// than ending the flow in a log.
package com.novelrealm.mobile.core.data.library.favorite

import com.novelrealm.mobile.core.data.novel.LibraryNovel
import com.novelrealm.mobile.core.data.novel.LibraryRepository
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retry

class GetLibraryNovel(private val libraryRepository: LibraryRepository) {

    suspend fun await(): List<LibraryNovel> = libraryRepository.getLibraryNovel()

    // A view read while its rows change can come back with a null column for a moment; Mihon reads it again
    fun subscribe(): Flow<List<LibraryNovel>> = libraryRepository.getLibraryNovelAsFlow().retry { cause ->
        (cause is NullPointerException).also { if (it) delay(RETRY_DELAY) }
    }

    private companion object {
        val RETRY_DELAY = 0.5.seconds
    }
}
