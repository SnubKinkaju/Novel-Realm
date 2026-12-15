// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, core/src/main/kotlin/keiyoushi/source/model/UrlWithoutDomain.kt.
// Modified for Novel Realm: public, for the immutable SNovel and SChapter built with it.
package com.novelrealm.mobile.core.data.source.novel

import java.net.URI
import java.net.URISyntaxException

/** [url] without its scheme and domain, as [SNovel.url] and [SChapter.url] keep it; [url] itself when unreadable. */
fun urlWithoutDomain(url: String): String = try {
    val uri = URI(url.replace(" ", "%20"))

    buildString {
        append(uri.path)
        uri.query?.let { append('?').append(it) }
        uri.fragment?.let { append('#').append(it) }
    }
} catch (_: URISyntaxException) {
    url
}
