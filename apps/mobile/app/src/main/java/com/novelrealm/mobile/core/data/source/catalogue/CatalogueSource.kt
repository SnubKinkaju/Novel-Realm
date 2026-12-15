// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/CatalogueSource.kt.
// Modified for Novel Realm: without the bridges to the deprecated RxJava calls.
package com.novelrealm.mobile.core.data.source.catalogue

/** A source with a catalogue to browse, in one language. */
interface CatalogueSource : Source {

    /** An ISO 639-1 code in lower case, or `all` for a site of several languages. */
    override val lang: String
}
