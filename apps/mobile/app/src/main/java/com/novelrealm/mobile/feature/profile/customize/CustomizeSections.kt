package com.novelrealm.mobile.feature.profile.customize

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceGroupHeader
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** [bannerUrl] is the banner the profile shows, a picture just picked included. */
@Composable
internal fun CustomizeSections(state: CustomizeUiState, onAction: (CustomizeAction) -> Unit,
    navigation: CustomizeNavigation, bannerUrl: String?) {
    val draft = state.draft ?: return

    Column {
        PreferenceGroupHeader("Couleurs du profil")
        AccentSwatches(draft.accent, bannerUrl, !state.saving) { onAction(CustomizeAction.SetAccent(it)) }

        PreferenceGroupHeader("Vitrine")
        ShowcaseRows(state, navigation)

        PreferenceGroupHeader("Sur mon profil")
        ProfileVisibilityRows(state, onAction, navigation)

        state.profile?.let { profile ->
            val preview = NrButtonSpec("Voir mon profil comme un membre", NrButtonKind.Text,
                icon = Icons.Outlined.Visibility)
            NrButton(preview, { navigation.onPreview(profile.member.id) }, Modifier.padding(NrSpace.sm))
        }
    }
}
