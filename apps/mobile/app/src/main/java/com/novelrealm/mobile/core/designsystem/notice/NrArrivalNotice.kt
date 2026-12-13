package com.novelrealm.mobile.core.designsystem.notice

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
fun NrArrivalNotice(count: Int, onShow: () -> Unit, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    if (count <= 0) return

    val label = pluralStringResource(R.plurals.kit_arrival_post_count, count, count)
    NrButton(NrButtonSpec(label, NrButtonKind.Tonal, icon = Icons.Outlined.ArrowUpward), onShow,
        modifier.semantics { liveRegion = LiveRegionMode.Polite }, owner = owner)
}
