// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/core/preference/PreferenceMutableState.kt.
// Modified for Novel Realm: the package, @Stable, and rememberPreferenceMutableState for Mihon's
// `remember { preference.asState(scope) }`.
package com.novelrealm.mobile.core.preference.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.novelrealm.mobile.core.preference.store.Preference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** A Compose state that shows [preference] as long as [scope] lives, and writes it when set. */
@Stable
class PreferenceMutableState<T>(private val preference: Preference<T>, scope: CoroutineScope) : MutableState<T> {

    private val state = mutableStateOf(preference.get())

    init {
        preference.changes()
            .onEach { state.value = it }
            .launchIn(scope)
    }

    override var value: T
        get() = state.value
        set(value) {
            preference.set(value)
        }

    override fun component1(): T = state.value

    override fun component2(): (T) -> Unit = preference::set
}

fun <T> Preference<T>.asState(scope: CoroutineScope) = PreferenceMutableState(this, scope)

/** [preference] as a state of the composition, which follows it while the composable stays. */
@Composable
fun <T> rememberPreferenceMutableState(preference: Preference<T>): PreferenceMutableState<T> {
    val scope = rememberCoroutineScope()

    return remember(preference) { preference.asState(scope) }
}
