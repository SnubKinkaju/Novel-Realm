package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.feature.reader.comment.discussion.commentsTitle
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThreadSheetHeader(count: Long, onAction: (PassageSocialAction) -> Unit) {
    AppBar(commentsTitle(count), options = AppBarOptions(actions = {
        NrIconButton(NrIconButtonSpec("Citer le passage", Icons.Outlined.FormatQuote),
            { onAction(PassageSocialAction.QuoteThreadBlock) })
        NrIconButton(NrIconButtonSpec("Fermer", Icons.Outlined.Close), { onAction(PassageSocialAction.CloseThread) })
    }, windowInsets = WindowInsets(0)))
}
