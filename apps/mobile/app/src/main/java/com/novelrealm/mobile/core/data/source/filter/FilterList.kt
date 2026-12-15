// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/FilterList.kt.
// Modified for Novel Realm: without Compose's @Stable, which the data layer does not import, and equal only to itself
// in place of an equals that always answers false.
package com.novelrealm.mobile.core.data.source.filter

/**
 * The filters of a source, in the order its filter sheet shows them. Two lists are never equal unless they are the
 * same list: the sheet edits the states in place, so a list built again after an edit always reaches the screen.
 */
class FilterList(val list: List<Filter<*>>) : List<Filter<*>> by list {

    constructor(vararg filters: Filter<*>) : this(filters.asList())
}
