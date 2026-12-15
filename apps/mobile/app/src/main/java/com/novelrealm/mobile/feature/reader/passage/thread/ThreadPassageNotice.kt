package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialUiState

/**
 * What the thread says of its passage once the text changed: for a passage gone from the chapter, the excerpt its
 * comments kept and that it is gone; for a paragraph edited since, that some comments answer its former text.
 */
@Composable
internal fun ThreadPassageNotice(uiState: PassageSocialUiState, modifier: Modifier = Modifier) {
    val moved = uiState.moved
    val message = when {
        moved != null -> R.string.reader_passage_moved_message
        uiState.threadChanged -> R.string.reader_passage_changed_message
        else -> return
    }

    Column(modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        moved?.excerpt?.let { excerpt -> NrText(NrTextRole.Secondary, excerpt) }

        NrText(NrTextRole.Meta, stringResource(message))
    }
}
