// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/tachiyomi/core/common/preference/CheckboxState.kt
// and app/src/main/java/eu/kanade/core/preference/CheckboxState.kt.
// Modified for Novel Realm: the package, the two files in one, and CheckboxState named CheckboxChoice, as a class
// named State here is a remembered state holder of a screen.
package com.novelrealm.mobile.core.preference.checkbox

import androidx.compose.ui.state.ToggleableState

/** The state of one row of a checkbox list, such as the categories of a novel, and the state a tap leads to. */
sealed class CheckboxChoice<T>(open val value: T) {

    abstract fun next(): CheckboxChoice<T>

    sealed class State<T>(override val value: T) : CheckboxChoice<T>(value) {
        data class Checked<T>(override val value: T) : State<T>(value)
        data class None<T>(override val value: T) : State<T>(value)

        val isChecked: Boolean
            get() = this is Checked

        override fun next(): CheckboxChoice<T> = when (this) {
            is Checked -> None(value)
            is None -> Checked(value)
        }
    }

    sealed class TriState<T>(override val value: T) : CheckboxChoice<T>(value) {
        data class Include<T>(override val value: T) : TriState<T>(value)
        data class Exclude<T>(override val value: T) : TriState<T>(value)
        data class None<T>(override val value: T) : TriState<T>(value)

        override fun next(): CheckboxChoice<T> = when (this) {
            is Exclude -> None(value)
            is Include -> Exclude(value)
            is None -> Include(value)
        }
    }
}

inline fun <T> T.asCheckboxChoice(condition: (T) -> Boolean): CheckboxChoice.State<T> =
    if (condition(this)) CheckboxChoice.State.Checked(this) else CheckboxChoice.State.None(this)

inline fun <T> List<T>.mapAsCheckboxChoice(condition: (T) -> Boolean): List<CheckboxChoice.State<T>> =
    map { it.asCheckboxChoice(condition) }

fun <T> CheckboxChoice.TriState<T>.asToggleableState(): ToggleableState = when (this) {
    is CheckboxChoice.TriState.Exclude -> ToggleableState.Indeterminate
    is CheckboxChoice.TriState.Include -> ToggleableState.On
    is CheckboxChoice.TriState.None -> ToggleableState.Off
}
