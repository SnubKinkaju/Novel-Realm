// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/components/BrowseIcons.kt.
// Modified for Novel Realm: one icon for the sources and the extensions, the logo of the site from the files of the
// extensions, and the letter of the site in a circle, coloured by its name, where Mihon draws its default icon.
package com.novelrealm.mobile.core.ui.avatar

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatar
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSpec
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** Mihon's grey behind an extension icon while it loads. */
private val ICON_PLACEHOLDER = NrPigment.artworkPlaceholder

/** Mihon's sizes of a source icon, and the height of a row it leads. */
object SourceIconSize {
    /** In the lists of sources, extensions and migration. */
    val list: Dp = NrSize.touch

    /** In the configuration of a migration, Mihon's default. */
    val compact: Dp = NrSocialGeometry.sourceIcon

    /** Mihon's `BaseBrowseItem`: a list icon with the vertical padding of the row above and below it. */
    val row: Dp = list + NrSpace.sm * 2
}

/**
 * The logo of a site where Mihon draws the icon of its extension, in a small rounded square; the letter of the site,
 * in a circle coloured by its [name], when it has no [icon] or its bytes fail to decode, so that a site keeps its
 * colour from the Extensions tab to the Sources tab and a migration. [icon] is what Coil draws, the `ExtensionIcon` of
 * the site, which the data layer gives and the image loader reads from the files of the extensions at hand.
 */
@Composable
fun SourceIcon(name: String, icon: Any?, modifier: Modifier = Modifier, size: Dp = SourceIconSize.list) {
    var failed by remember(icon) { mutableStateOf(false) }

    if (icon == null || failed) {
        NrAvatar(NrAvatarSpec(name, colorKey = name.hashCode(), size = size), modifier)
    } else {
        AsyncImage(
            model = icon,
            contentDescription = null,
            modifier = modifier.size(size).clip(NrShape.tiny),
            placeholder = remember { ColorPainter(ICON_PLACEHOLDER) },
            onError = { failed = true },
        )
    }
}
