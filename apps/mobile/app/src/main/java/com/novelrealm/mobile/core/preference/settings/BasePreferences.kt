// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/domain/base/BasePreferences.kt.
// Modified for Novel Realm: the two modes of the app only; no extension installer, renderer, onboarding, installation
// id, campaign or skipped update, which the app has elsewhere or not at all.
package com.novelrealm.mobile.core.preference.settings

import com.novelrealm.mobile.core.preference.store.Preference
import com.novelrealm.mobile.core.preference.store.PreferenceStore

/** The modes of the whole app: only the downloaded chapters, and reading without leaving a trace. */
class BasePreferences(preferenceStore: PreferenceStore) {

    val downloadedOnly: Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("pref_downloaded_only"), false)

    val incognitoMode: Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("incognito_mode"), false)
}
