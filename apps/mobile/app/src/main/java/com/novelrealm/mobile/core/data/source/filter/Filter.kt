// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/Filter.kt.
// Modified for Novel Realm: open classes in place of abstract ones that declare nothing abstract.
package com.novelrealm.mobile.core.data.source.filter

/**
 * A filter of a source's search. Its [state] is what the filter sheet edits in place, as Mihon's sheet does, before
 * the search reads it back. A [name] that is a [FilterLabel] key shows the label of the app in its language.
 */
sealed class Filter<T>(val name: String, var state: T) {

    open class Header(name: String) : Filter<Any>(name, 0)

    open class Separator(name: String = "") : Filter<Any>(name, 0)

    open class Select<V>(name: String, val values: Array<V>, state: Int = 0) : Filter<Int>(name, state)

    open class Text(name: String, state: String = "") : Filter<String>(name, state)

    open class CheckBox(name: String, state: Boolean = false) : Filter<Boolean>(name, state)

    open class TriState(name: String, state: Int = STATE_IGNORE) : Filter<Int>(name, state) {

        fun isIgnored() = state == STATE_IGNORE

        fun isIncluded() = state == STATE_INCLUDE

        fun isExcluded() = state == STATE_EXCLUDE

        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }

    open class Group<V>(name: String, state: List<V>) : Filter<List<V>>(name, state)

    open class Sort(name: String, val values: Array<String>, state: Selection? = null) :
        Filter<Sort.Selection?>(name, state) {

        data class Selection(val index: Int, val ascending: Boolean)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true

        if (other !is Filter<*>) return false

        return name == other.name && state == other.state
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = HASH_FACTOR * result + (state?.hashCode() ?: 0)

        return result
    }

    private companion object {
        const val HASH_FACTOR = 31
    }
}
