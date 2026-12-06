package com.novelrealm.mobile.feature.account.deletion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec

private const val DELETE_ACCOUNT = "Supprimer mon compte"

/** The deletion of the account, drawn in the colour of danger, alone in its group at the end of the account. */
internal fun dangerZonePreferences(onDeleteRequest: () -> Unit): Preference.Group =
    Preference.Group("Zone de danger", listOf(
        Preference.Custom(DELETE_ACCOUNT) {
            NrListRow(NrRowSpec(DELETE_ACCOUNT, destructive = true, onClick = onDeleteRequest),
                leading = { NrIcon(NrIconSpec(Icons.Outlined.DeleteOutline)) })
        },
    ))
