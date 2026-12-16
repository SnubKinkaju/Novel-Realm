// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/tachiyomi/core/common/preference/Preference.kt.
// Modified for Novel Realm: the package, `toggle` of a switch without Kotlin's ignorable-return marker, and the
// `toggle` of a member of a set, which Mihon's interactors write out each time.
package com.novelrealm.mobile.core.preference.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** One setting under its key: read, written and observed, its default when it was never set. */
interface Preference<T> {

    fun key(): String

    fun get(): T

    fun set(value: T)

    fun isSet(): Boolean

    fun delete()

    fun defaultValue(): T

    /** The value now, then each new one. */
    fun changes(): Flow<T>

    fun stateIn(scope: CoroutineScope): StateFlow<T>

    companion object {
        private const val APP_STATE_PREFIX = "__APP_STATE_"
        private const val PRIVATE_PREFIX = "__PRIVATE_"

        /** A preference that a backup leaves out unless the member agrees, such as a secret. */
        fun isPrivate(key: String): Boolean = key.startsWith(PRIVATE_PREFIX)

        fun privateKey(key: String): String = "$PRIVATE_PREFIX$key"

        /** A state the app keeps for itself rather than a choice of the member's, which a backup leaves out. */
        fun isAppState(key: String): Boolean = key.startsWith(APP_STATE_PREFIX)

        fun appStateKey(key: String): String = "$APP_STATE_PREFIX$key"
    }
}

inline fun <reified T, R : T> Preference<T>.getAndSet(crossinline block: (T) -> R) = set(block(get()))

operator fun <T> Preference<Set<T>>.plusAssign(item: T) {
    set(get() + item)
}

operator fun <T> Preference<Set<T>>.plusAssign(items: Iterable<T>) {
    set(get() + items)
}

operator fun <T> Preference<Set<T>>.minusAssign(item: T) {
    set(get() - item)
}

/** Takes [item] out of the set when it is in, puts it in otherwise, as Mihon's `ToggleSource` and `ToggleLanguage`. */
fun <T> Preference<Set<T>>.toggle(item: T) {
    val held = get()

    set(if (item in held) held - item else held + item)
}

fun Preference<Boolean>.toggle(): Boolean {
    set(!get())

    return get()
}
