package com.novelrealm.mobile.core.ui.avatar

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

@Composable
internal fun MemberResultRow(id: Long, pseudo: String, avatarUrl: String?, open: (Long) -> Unit) {
    NrListRow(NrRowSpec(pseudo, onClick = { open(id) }), leading = {
        UserAvatar(AvatarIdentity(id, pseudo, avatarUrl), NrSize.touch)
    })
}
