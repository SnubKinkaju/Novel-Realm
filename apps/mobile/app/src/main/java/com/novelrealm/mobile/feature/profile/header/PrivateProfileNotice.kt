package com.novelrealm.mobile.feature.profile.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import androidx.compose.material3.Text

/**
 * Says in words why a profile shows nothing past its identity: the lock sits next to the sentence it stands for. A
 * member the viewer blocked shows « Débloquer » under it, as X does.
 */
@Composable
internal fun PrivateProfileNotice(profile: MemberProfileResponse, onUnblock: () -> Unit,
    modifier: Modifier = Modifier) {
    val pseudo = profile.member.pseudo
    val (icon, title, detail) = when {
        profile.blocked -> Triple(Icons.Outlined.Block, "Vous avez bloqué @$pseudo",
            "@$pseudo ne voit plus votre profil ni vos messages, et ne peut plus vous écrire.")
        profile.muted -> Triple(Icons.AutoMirrored.Outlined.VolumeOff, "Profil en sourdine",
            "Désactivez la sourdine pour revoir les citations et l'activité de @$pseudo.")
        profile.reported -> Triple(Icons.Outlined.Lock, "Profil signalé",
            "Vous ne voyez plus les citations et l'activité de @$pseudo.")
        else -> Triple(Icons.Outlined.Lock, "Ce profil est privé",
            "Suivez @$pseudo pour voir ses citations et son activité.")
    }

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth().padding(horizontal = NrSpace.xxl, vertical = NrSpace.section),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        CompositionLocalProvider(LocalContentColor provides muted) {
            NrIcon(NrIconSpec(icon, null, NrSize.iconState))
        }

        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = muted, textAlign = TextAlign.Center)

        if (profile.blocked) {
            NrPillButton(NrPillSpec("Débloquer", NrPillStyle.Outlined, clickLabel = "Débloquer @$pseudo"), onUnblock,
                Modifier.padding(top = NrSpace.sm))
        }
    }
}
