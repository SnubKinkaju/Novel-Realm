// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/interactor/
// GetDuplicateLibraryManga.kt.
// Modified for Novel Realm: manga renamed novel.
package com.novelrealm.mobile.core.data.library.favorite

import com.novelrealm.mobile.core.data.novel.DuplicateNovel
import com.novelrealm.mobile.core.data.novel.LibraryRepository
import com.novelrealm.mobile.core.data.novel.Novel

class GetDuplicateLibraryNovel(private val libraryRepository: LibraryRepository) {

    suspend operator fun invoke(novel: Novel): List<DuplicateNovel> =
        libraryRepository.getDuplicateLibraryNovel(novel.id, novel.title.lowercase())
}
