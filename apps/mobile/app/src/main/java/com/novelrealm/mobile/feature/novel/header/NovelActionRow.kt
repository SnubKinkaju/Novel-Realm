// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.header

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.designsystem.button.HeaderAction
import com.novelrealm.mobile.core.designsystem.button.HeaderActionSpec
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.library.NovelLibraryUiState
import java.util.Locale

@Composable
internal fun NovelActionRow(novel: NovelDetailResponse, library: NovelLibraryUiState,
    onAction: (NovelDetailAction) -> Unit) {
    val member = library.inLibrary
    val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = ContentAlpha.DISABLED)
    val heart = if (member) {
        HeaderActionSpec("Dans la bibliothèque", Icons.Filled.Favorite, MaterialTheme.colorScheme.primary)
    } else {
        HeaderActionSpec("Ajouter", Icons.Outlined.FavoriteBorder, inactive)
    }

    val command = if (member) NovelLibraryAction.RemoveFromLibrary else NovelLibraryAction.Add
    val manage = { onAction(NovelDetailAction.Library(NovelLibraryAction.Manage)) }
    val label = if (novel.ratingCount > 0) "Avis · %.1f".format(Locale.FRENCH, novel.averageRating) else "Avis"
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
        HeaderAction(heart.copy(enabled = !library.busy, longClick = manage.takeIf { member },
            longClickLabel = "Modifier les étagères".takeIf { member }), {
            onAction(NovelDetailAction.Library(command))
        }, Modifier.weight(1f))

        HeaderAction(HeaderActionSpec(label, Icons.Outlined.StarOutline, inactive), {
            onAction(NovelDetailAction.OpenReviews)
        }, Modifier.weight(1f))
    }
}
