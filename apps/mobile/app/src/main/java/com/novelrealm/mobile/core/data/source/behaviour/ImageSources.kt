// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: imageFromElement and getSrcSetImage.
// Modified for Novel Realm: the attributes read in the order a theme or site file gives, rather than a fixed list.
package com.novelrealm.mobile.core.data.source.behaviour

import org.jsoup.nodes.Element

private const val SRCSET = "srcset"
private val URL = Regex("""^https?://[^\s/$.?#].\S*$""")
private val WHITESPACE = Regex("""\s+""")
private val DESCRIPTOR = Regex("""^(\d+|\d+\.\d+)[wx]$""")

/**
 * The address of the image [element] shows, from the first of [attributes] it carries, lazy loaders' first: absolute,
 * and the largest candidate of a `srcset`. Null when it carries none of them.
 */
fun imageOf(element: Element, attributes: List<String>): String? {
    val attribute = attributes.firstOrNull(element::hasAttr) ?: return null
    val value = element.absUrl(attribute).ifEmpty { element.attr(attribute) }

    return if (attribute == SRCSET) largestOfSrcSet(element.attr(SRCSET)) else value.takeIf { it.isNotBlank() }
}

/** The largest candidate of a `srcset` by its descriptor, or else the one whose address sorts last, as in keiyoushi. */
internal fun largestOfSrcSet(srcset: String): String? {
    val candidates = srcset.split(',')
        .map { it.trim().split(WHITESPACE, limit = 2) }
        .filter { it.isNotEmpty() && URL.matches(it[0]) }
    val described = candidates.mapNotNull { candidate ->
        candidate.getOrNull(1)?.let(DESCRIPTOR::matchEntire)?.groupValues?.get(1)?.toFloatOrNull()?.let {
            candidate[0] to it
        }
    }

    return described.maxByOrNull { it.second }?.first ?: candidates.maxOfOrNull { it.first() }
}
