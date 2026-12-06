package com.novelrealm.mobile.feature.messages.sharing

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.client.model.MessageKind
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

/** What « + » attaches: a novel, a chapter, a quote, or a GIF, which [onPick] receives as null. */
@Composable
internal fun AttachSheet(gifs: Boolean, onPick: (MessageKind?) -> Unit, onDismiss: () -> Unit) {
    NrSheet(NrSheetSpec("Joindre"), onDismiss) {
        AttachRow("Roman", Icons.AutoMirrored.Outlined.MenuBook) { onPick(MessageKind.NOVEL) }
        AttachRow("Chapitre", Icons.Outlined.Bookmarks) { onPick(MessageKind.CHAPTER) }
        AttachRow("Citation", Icons.Outlined.FormatQuote) { onPick(MessageKind.QUOTE) }

        if (gifs) AttachRow("GIF", Icons.Outlined.GifBox) { onPick(null) }
    }
}

@Composable
private fun AttachRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    NrListRow(NrRowSpec(title, onClick = onClick), leading = {
        Icon(icon, null, Modifier.size(NrSize.iconAction), MaterialTheme.colorScheme.onSurfaceVariant)
    })
}
