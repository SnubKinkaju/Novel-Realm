package com.novelrealm.mobile.core.ui.person

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec

/** The items of a member row's menu, in the order the menu shows them; each list offers only those it lists. */
enum class MemberMenuItem(val label: String, val icon: ImageVector, val destructive: Boolean = false) {
    Message("Envoyer un message", Icons.Outlined.MailOutline),
    StopSuggesting("Ne plus suggérer", Icons.Outlined.VisibilityOff),
    ForgetRecent("Retirer des récents", Icons.Outlined.Close),
    RemoveFollower("Retirer cet abonné", Icons.Outlined.PersonRemove, destructive = true),
    Mute("Mettre en sourdine", Icons.AutoMirrored.Outlined.VolumeOff),
    Report("Signaler", Icons.Outlined.Flag),
}

data class MemberMenuSpec(val items: List<MemberMenuItem>, val pick: (MemberMenuItem) -> Unit)

/** A person row whose long press opens its menu, titled with the member's pseudo; no row has a « … » or a swipe. */
@Composable
fun MemberRow(row: PersonRowSpec, events: PersonRowEvents, menu: MemberMenuSpec, modifier: Modifier = Modifier) {
    MemberMenuHost(row.person.pseudo, menu, modifier) { open -> PersonRow(row, events.copy(hold = open)) }
}

/** Anchors a member's menu on [content], which receives what opens it, or null when the menu offers nothing. */
@Composable
fun MemberMenuHost(title: String, menu: MemberMenuSpec, modifier: Modifier = Modifier,
    content: @Composable (open: (() -> Unit)?) -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val actions = menu.items.sortedBy { it.ordinal }.map { item ->
        NrMenuItemSpec(item.label, { menu.pick(item) }, item.icon, destructive = item.destructive)
    }

    NrMenu(NrMenuSpec(open, actions, title = title), { open = false }, modifier) {
        content({ open = true }.takeIf { actions.isNotEmpty() })
    }
}
