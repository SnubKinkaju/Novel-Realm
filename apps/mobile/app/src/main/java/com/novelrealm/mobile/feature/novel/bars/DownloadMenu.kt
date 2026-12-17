// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/components/
// DownloadDropdownMenu.kt and the download action of app/src/main/java/eu/kanade/presentation/manga/components/
// MangaToolbar.kt.
// Modified for Novel Realm: the menu of main's novel page, DownloadMenu, with its number of the member's own asked in
// a dialog.
package com.novelrealm.mobile.feature.novel.bars

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.menu.NrMenuButton
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.download.DownloadAmount

private const val MAX_DIGITS = 4

/**
 * The download button of the bar and its menu, as Mihon's DownloadDropdownMenu: next chapters, unread, bookmarked or
 * all.
 */
@Composable
internal fun DownloadMenu(onRequest: (DownloadAmount, Int) -> Unit, modifier: Modifier = Modifier) {
    var custom by rememberSaveable { mutableStateOf(false) }

    val options = DownloadAmount.entries.map { amount ->
        NrMenuItemSpec(amount.label.resolve(), {
            if (amount == DownloadAmount.CUSTOM) custom = true else onRequest(amount, 0)
        })
    }

    NrMenuButton(options, modifier, stringResource(R.string.common_download), Icons.Outlined.Download)

    if (custom) {
        CustomAmountDialog({ custom = false }) { count ->
            custom = false
            onRequest(DownloadAmount.CUSTOM, count)
        }
    }
}

@Composable
private fun CustomAmountDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val count = value.text.toIntOrNull()?.takeIf { it > 0 }
    val field = NrFieldModel(value, stringResource(R.string.novel_download_chapter_count_label), NrFieldKind.Number)

    NrConfirmDialog(NrConfirmation(stringResource(R.string.novel_download_next_unread_title), "",
        stringResource(R.string.common_download), enabled = count != null, field = field),
        NrConfirmEvents({ count?.let(onConfirm) }, onDismiss, onInput = {
            value = it.copy(text = it.text.filter(Char::isDigit).take(MAX_DIGITS))
        }))
}
