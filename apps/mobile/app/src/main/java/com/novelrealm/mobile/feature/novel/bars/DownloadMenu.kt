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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.feature.novel.download.DownloadAmount

private const val MAX_DIGITS = 4

/**
 * The download button of the bar and its menu, as Mihon's DownloadDropdownMenu: next chapters, unread, bookmarked or
 * all.
 */
@Composable
internal fun DownloadMenu(onRequest: (DownloadAmount, Int) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(false) }

    Box(modifier) {
        IconButton({ open = !open }) {
            Icon(Icons.Outlined.Download, stringResource(R.string.common_download))
        }

        DropdownMenu(open, { open = false }) {
            DownloadAmount.entries.forEach { amount ->
                DropdownMenuItem({ Text(amount.label.resolve()) }, {
                    open = false

                    if (amount == DownloadAmount.CUSTOM) custom = true else onRequest(amount, 0)
                })
            }
        }
    }

    if (custom) {
        CustomAmountDialog({ custom = false }) { count ->
            custom = false
            onRequest(DownloadAmount.CUSTOM, count)
        }
    }
}

@Composable
private fun CustomAmountDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val count = text.toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.novel_download_next_unread_title)) },
        text = {
            OutlinedTextField(text, { value -> text = value.filter(Char::isDigit).take(MAX_DIGITS) },
                singleLine = true, label = { Text(stringResource(R.string.novel_download_chapter_count_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = {
            TextButton({ count?.let(onConfirm) }, enabled = count != null) {
                Text(stringResource(R.string.common_download))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}
