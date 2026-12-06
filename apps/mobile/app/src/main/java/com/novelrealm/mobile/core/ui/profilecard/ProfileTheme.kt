package com.novelrealm.mobile.core.ui.profilecard

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import com.novelrealm.mobile.core.designsystem.seedtheme.SeedTheme
import com.novelrealm.mobile.core.designsystem.seedtheme.rememberImageSeed
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette

/** The profile colour a member picks to keep the app's own colours on their profile. */
const val PROFILE_COLOURS_NONE = "none"

/**
 * Draws [content] in the colours a member gave their profile, which every visitor sees: without a choice, those of
 * the banner ([bannerUrl], a server path or a picture of the device); one of the six colours; or, for
 * [PROFILE_COLOURS_NONE], the app's own. [content] is told whether the page draws in the profile's own colours right
 * now: not while its banner is sampled, for a banner too grey to give a colour, nor for [PROFILE_COLOURS_NONE], so
 * that nothing claims a tint the page does not show.
 */
@Composable
fun ProfileTheme(accent: String?, bannerUrl: String?, content: @Composable (tinted: Boolean) -> Unit) {
    val banner = rememberImageSeed(pictureUrl(bannerUrl).takeIf { accent == null })
    val seed = when (accent) {
        null -> banner
        PROFILE_COLOURS_NONE -> null
        else -> AccentPalette.find(accent)?.base?.toArgb()
    }

    SeedTheme(seed) { content(seed != null) }
}
