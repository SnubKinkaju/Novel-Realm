// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// presentation-core/src/main/java/tachiyomi/presentation/core/util/Preference.kt.
// Modified for Novel Realm: collected with the lifecycle of the screen, as every state of the app is, and the first
// value read once rather than at each composition.
package com.novelrealm.mobile.core.preference.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novelrealm.mobile.core.preference.store.Preference

/** The value of the preference, drawn again at each change while the screen is started. */
@Composable
fun <T> Preference<T>.collectAsState(): State<T> {
    val flow = remember(this) { changes() }
    val initial = remember(this) { get() }

    return flow.collectAsStateWithLifecycle(initialValue = initial)
}
