// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/util/system/LocaleHelper.kt
// (getSourceDisplayName).
// Modified for Novel Realm: a composable that reads the names of the groups from the resources of the app.
package com.novelrealm.mobile.feature.explore.languages

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.sources.SourceLanguages

/** The name of a group of sources or extensions: a language in its own name, or the group that is no language. */
@Composable
internal fun sourceLanguageName(language: String): String = when (language) {
    SourceLanguages.LAST_USED -> stringResource(R.string.explore_last_used_header)
    SourceLanguages.PINNED -> stringResource(R.string.explore_pinned_header)
    SourceLanguages.OTHER -> stringResource(R.string.explore_other_language_header)
    SourceLanguages.MULTI -> stringResource(R.string.explore_multi_language_header)
    else -> SourceLanguages.displayName(language)
}
