package com.novelrealm.mobile.feature.profile.header

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.novelrealm.client.model.MemberAction
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.ui.notification.NotificationBell
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.overview.ProfileUiState
import com.novelrealm.mobile.feature.profile.report.ReportMemberRoute

/**
 * Anyone shares from the bar, then the owner's preview, the bell, and the settings at the edge as a menu sits; a
 * visitor finds the safety actions in the overflow.
 */
@Composable
internal fun ProfileTopActions(state: ProfileUiState, navigation: ProfileNavigation, change: (MemberCommand) -> Unit) {
    if (state.preview) return

    val context = LocalContext.current
    val profile = state.profile
    val actions = profile?.actions.orEmpty()

    if (profile != null) {
        NrIconButton(NrIconButtonSpec("Partager le profil", Icons.Outlined.Share),
            { shareProfile(context, profile.member.pseudo) })
    }

    if (profile != null && state.owner) {
        NrIconButton(NrIconButtonSpec("Voir comme un membre", Icons.Outlined.Visibility),
            { navigation.onPreview(profile.member.id) })
    }

    if (profile != null && !state.owner) VisitorMenu(profile, state.busy, navigation, change)

    NotificationBell(navigation.bell)

    if (MemberAction.SETTINGS in actions || (profile == null && navigation.onBack == null)) {
        NrIconButton(NrIconButtonSpec("Paramètres", Icons.Outlined.Settings), navigation.onSettings)
    }
}

internal fun shareProfile(context: Context, pseudo: String) {
    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "@$pseudo sur Novel Realm")
    context.startActivity(Intent.createChooser(share, "Partager le profil"))
}

@Composable
private fun VisitorMenu(profile: MemberProfileResponse, busy: Boolean, navigation: ProfileNavigation,
    change: (MemberCommand) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var blocking by rememberSaveable { mutableStateOf(false) }
    val items = safetyItems(profile.actions, change,
        { navigation.onOpen(ReportMemberRoute(profile.member.id, profile.member.pseudo)) }, { blocking = true })

    if (items.isEmpty()) return

    NrMenu(NrMenuSpec(expanded, items), { expanded = false }) {
        NrIconButton(NrIconButtonSpec("Options du profil", Icons.Outlined.MoreVert), { if (!busy) expanded = true })
    }

    if (blocking) {
        NrConfirmDialog(NrConfirmation("Bloquer @${profile.member.pseudo} ?",
            "Vos abonnements réciproques et vos demandes seront supprimés.", "Bloquer", destructive = true),
            NrConfirmEvents({
                blocking = false
                change(MemberCommand.Block)
            }, { blocking = false }))
    }
}

private fun safetyItems(allowed: List<MemberAction>, change: (MemberCommand) -> Unit,
    report: () -> Unit, block: () -> Unit) = allowed.mapNotNull { action ->
    when (action) {
        MemberAction.MUTE -> NrMenuItemSpec("Mettre en sourdine", { change(MemberCommand.Mute) },
            Icons.AutoMirrored.Outlined.VolumeOff)
        MemberAction.UNMUTE -> NrMenuItemSpec("Désactiver la sourdine", { change(MemberCommand.Unmute) },
            Icons.AutoMirrored.Outlined.VolumeOff)
        MemberAction.REPORT -> NrMenuItemSpec("Signaler", report, Icons.Outlined.Flag)
        MemberAction.BLOCK -> NrMenuItemSpec("Bloquer", block, Icons.Outlined.Block, destructive = true)
        else -> null
    }
}
