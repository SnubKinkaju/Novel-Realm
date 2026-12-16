// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/mihon/domain/common/PartialUpdate.kt.
// Modified for Novel Realm: an open class rather than an abstract one, having no abstract member.
package com.novelrealm.mobile.core.database.write

import kotlin.properties.Delegates
import kotlin.reflect.KProperty

/**
 * An update that says which fields it sets, so that setting a field to null is told apart from leaving it alone.
 */
open class PartialUpdate {

    private val assigned = mutableSetOf<String>()

    fun isSet(property: KProperty<*>): Boolean = property.name in assigned

    protected fun <T> field(initial: T) = Delegates.observable(initial) { property, _, _ ->
        assigned += property.name
    }
}
