// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/history/components/HistoryDialogs.kt
// and the dialogs of app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryTab.kt.
// Modified for Novel Realm: drawn with the design kit; the heart's dialogs in HistoryFavoritePanel; no migration
// dialog yet, a duplicate opening its own page instead.
package com.novelrealm.mobile.feature.history.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.window.Dialog
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.choice.NrCheckRow
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.feature.history.favorite.HistoryFavoriteLinks
import com.novelrealm.mobile.feature.history.favorite.HistoryFavoritePanel

/** The dialog History holds, if any; the links lead out of the heart's dialogs. */
@Composable
internal fun HistoryDialogs(dialog: HistoryDialog?, onAction: (HistoryAction) -> Unit, links: HistoryChrome) {
    val dismiss = { onAction(HistoryAction.DismissDialog) }

    when (dialog) {
        is HistoryDialog.Delete -> HistoryDeleteDialog(dismiss) { everything ->
            onAction(HistoryAction.Remove(dialog.history, everything))
        }
        HistoryDialog.DeleteAll -> HistoryDeleteAllDialog(dismiss) { onAction(HistoryAction.RemoveAll) }
        is HistoryDialog.Favorite -> HistoryFavoritePanel(dialog.novelId, HistoryFavoriteLinks(onDone = dismiss,
            onOpenNovel = { onAction(HistoryAction.OpenNovel(it)) }, onOpenCategories = links.onOpenCategories,
            onMigrate = links.onMigrate))
        null -> Unit
    }
}

/** Mihon's removal of a reading, with its box to reset every chapter of the novel instead. */
@Composable
internal fun HistoryDeleteDialog(onDismissRequest: () -> Unit, onDelete: (Boolean) -> Unit) {
    var removeEverything by remember { mutableStateOf(false) }
    val title = stringResource(R.string.history_remove_title)

    Dialog(onDismissRequest = onDismissRequest) {
        NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, NrShape.hero, NrElevation.modal),
            Modifier.semantics { paneTitle = title }) {
            Column(Modifier.padding(NrSpace.xl), verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
                NrText(NrTextRole.Title, title)
                NrText(NrTextRole.Body, stringResource(R.string.history_remove_message))
                NrCheckRow(NrChoiceRow(stringResource(R.string.history_clear_novel_description)),
                    ToggleableState(removeEverything), { removeEverything = !removeEverything })
                NrButton(NrButtonSpec(title, NrButtonKind.Destructive), {
                    onDelete(removeEverything)
                    onDismissRequest()
                }, Modifier.fillMaxWidth())

                NrButton(NrButtonSpec(stringResource(R.string.common_cancel), NrButtonKind.Text), onDismissRequest,
                    Modifier.fillMaxWidth())
            }
        }
    }
}

/** Mihon's question before the whole History is cleared. */
@Composable
internal fun HistoryDeleteAllDialog(onDismissRequest: () -> Unit, onDelete: () -> Unit) {
    val prompt = NrConfirmation(stringResource(R.string.history_clear_all_title),
        stringResource(R.string.history_clear_all_confirm), stringResource(R.string.history_clear_all_label),
        destructive = true)

    NrConfirmDialog(prompt, NrConfirmEvents({
        onDelete()
        onDismissRequest()
    }, onDismissRequest))
}
