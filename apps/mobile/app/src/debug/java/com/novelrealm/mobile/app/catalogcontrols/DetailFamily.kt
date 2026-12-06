package com.novelrealm.mobile.app.catalogcontrols

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.choice.NrSegments
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

private const val EXAMPLE_BOOKMARKS = 4
private const val EXAMPLE_CHAPTERS = 40

internal val DetailFamily = CatalogFamily("Listes de chapitres", "detail", page = { this.DetailExample(it) })

@Composable
private fun NrAppearance.DetailExample(close: () -> Unit) {
    val appearance = this

    var selected by rememberSaveable { mutableStateOf("Chapitres") }
    val options = listOf("Chapitres", "Signets").map { NrChoice(it, it) }
    val top = NrTopBarSpec("Les Marées d’Ardent", close)
    NrScreen(NrFrame.Detail(top, bottomBar = {
        NrButton(NrButtonSpec("Reprendre le chapitre 8"), close,
            Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.xs), owner = appearance)
    }, listRestorationKey = selected)) { padding ->
        androidx.compose.foundation.layout.Column(Modifier.padding(padding)) {
            NrSegments(NrChoiceGroup(options, selected), { selected = it }, Modifier.padding(horizontal = NrSpace.lg),
                owner = appearance)
            LazyColumn(state = rememberLazyListState()) {
                items(if (selected == "Signets") EXAMPLE_BOOKMARKS else EXAMPLE_CHAPTERS) { index ->
                    appearance.NrListRow(NrRowSpec("Chapitre ${index + 1}"), trailing = {
                        if (selected == "Signets") NrIcon(NrIconSpec(Icons.Outlined.Bookmark, "Signet"))
                    })
                }
            }
        }
    }
}
