package com.novelrealm.mobile.core.designsystem.paging

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyContent
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * The last item of a list whose next page failed, in the place and at the height of [NrLoadingFooter]: the reason and
 * « Réessayer », centred, while the rows above stay.
 */
@Composable
fun NrPageError(message: String, retry: () -> Unit, modifier: Modifier = Modifier) {
    val retryLabel = stringResource(R.string.common_retry)

    val commands = remember(retry, retryLabel) { listOf(EmptyScreenCommand(retryLabel, Icons.Rounded.Refresh, retry)) }

    EmptyContent(message, modifier.fillMaxWidth().padding(vertical = NrSpace.lg), commands, decoration = {})
}
