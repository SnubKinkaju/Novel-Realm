package com.novelrealm.mobile.app.catalogscenes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.row.NrStickySection
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
internal fun HistoryScene(visible: List<Int> = books.indices.toList(), owner: NrAppearance = materialAppearance()) {
    Column {
        NrStickySection("Historique du jour")
        visible.forEach { index ->
            val book = books[index]
            val chapter = if (index == 0) "Chapitre 12 · Le retour" else "Chapitre 4 · La traversée"
            val time = if (index == 0) "10 h 42" else "9 h 15"
            owner.NrListRow(NrRowSpec(book.title, chapter), leading = {
                Image(painterResource(book.art), null, Modifier.size(NrSize.touch).clip(NrShape.small),
                    contentScale = ContentScale.Crop)
            }, trailing = { NrText(NrTextRole.Meta, time) })
        }
    }
}
