package com.novelrealm.mobile.feature.account.deletion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec

/** The deletion of the account, drawn in the colour of danger, alone in its group at the end of the account. */
@Composable
internal fun dangerZonePreferences(onDeleteRequest: () -> Unit): Preference.Group =
    Preference.Group(stringResource(R.string.account_danger_zone_title), listOf(
        Preference.Custom(stringResource(R.string.account_delete_title)) {
            NrListRow(NrRowSpec(stringResource(R.string.account_delete_title), destructive = true,
                onClick = onDeleteRequest),
                leading = { NrIcon(NrIconSpec(Icons.Outlined.DeleteOutline)) })
        },
    ))
