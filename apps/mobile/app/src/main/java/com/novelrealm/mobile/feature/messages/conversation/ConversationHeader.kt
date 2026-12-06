// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.messages.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.feature.messages.preview.avatar

/** The bar of a conversation: the member, who types or is muted under the name, and the info button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConversationHeader(chat: DirectConversationResponse, typing: Boolean, nav: ConversationNavigation,
    onInfo: () -> Unit) {
    val peer = chat.member
    val colors = MaterialTheme.colorScheme

    AppBar(titleContent = {
        Row(Modifier.heightIn(min = NrSize.touch).clickable(onClickLabel = "Voir le profil") { nav.onMember(peer.id) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            UserAvatar(peer.avatar(), NrSize.iconState)
            Column {
                Text(peer.pseudo, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall)

                when {
                    typing -> Text("écrit…", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                    chat.muted -> Text("En sourdine", color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }, options = AppBarOptions(navigateUp = nav.onBack, actions = {
        NrIconButton(NrIconButtonSpec("Infos de la conversation", Icons.Outlined.Info), onInfo)
    }, windowInsets = WindowInsets(0)))
}
