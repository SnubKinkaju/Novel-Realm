// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.novel.download.ChapterDownloadRequest
import com.novelrealm.mobile.feature.novel.download.DownloadAmount
import com.novelrealm.mobile.core.designsystem.text.resolve

private const val MAX_DIGITS = 4

/** The download button of the top bar and its menu, as Mihon's DownloadDropdownMenu: next chapters, unread or all. */
@Composable
internal fun DownloadMenu(enabled: Boolean = true, onRequest: (ChapterDownloadRequest.Amount) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(false) }

    Box {
        IconButton({ open = !open }, enabled = enabled) { Icon(Icons.Outlined.Download,
            stringResource(R.string.common_download)) }
        DropdownMenu(open, { open = false }) {
            DownloadAmount.entries.forEach { amount ->
                DropdownMenuItem({ Text(amount.label.resolve()) }, {
                    open = false

                    if (amount == DownloadAmount.CUSTOM) {
                        custom = true
                    } else {
                        onRequest(ChapterDownloadRequest.Amount(amount))
                    }
                })
            }
        }
    }

    if (custom) CustomAmountDialog({ custom = false }) { count ->
        custom = false
        onRequest(ChapterDownloadRequest.Amount(DownloadAmount.CUSTOM, count))
    }
}

@Composable
private fun CustomAmountDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val count = text.toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(onDismissRequest = onDismiss, title = {
        Text(stringResource(R.string.novel_download_next_unread_title))
    },
        text = {
            OutlinedTextField(text, { value -> text = value.filter(Char::isDigit).take(MAX_DIGITS) },
                singleLine = true, label = { Text(stringResource(R.string.novel_download_chapter_count_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton({ count?.let(onConfirm) }, enabled = count != null) {
            Text(stringResource(R.string.common_download))
        } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}
