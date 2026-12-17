package com.novelrealm.mobile.feature.socialfeed.chrome

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.FloatingButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrFloatingButton

/** « Publier », X's round button in the accent: it never shrinks, never fades and has no long press. */
@Composable
fun PublishButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(com.novelrealm.mobile.R.string.feed_publish_description)
    NrFloatingButton(FloatingButtonSpec(description, Icons.Outlined.Edit, onClick), modifier)
}
