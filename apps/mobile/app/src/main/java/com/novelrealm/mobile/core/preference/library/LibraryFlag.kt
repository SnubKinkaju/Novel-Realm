// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/library/model/Flag.kt.
// Modified for Novel Realm: the package and the file name.
package com.novelrealm.mobile.core.preference.library

/** A value kept as bits of a flags column, such as the sort of a category. */
interface Flag {
    val flag: Long
}

/** The bits a [Flag] owns in its column, cleared before it is written. */
interface Mask {
    val mask: Long
}

interface FlagWithMask : Flag, Mask

operator fun Long.contains(other: Flag): Boolean =
    if (other is Mask) other.flag == this and other.mask else other.flag == this

operator fun Long.plus(other: Flag): Long =
    if (other is Mask) this and other.mask.inv() or (other.flag and other.mask) else this or other.flag

operator fun Flag.plus(other: Flag): Long =
    if (other is Mask) flag and other.mask.inv() or (other.flag and other.mask) else flag or other.flag
