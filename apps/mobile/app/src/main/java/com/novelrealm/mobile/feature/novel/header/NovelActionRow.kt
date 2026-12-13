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
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.HeaderAction
import com.novelrealm.mobile.core.designsystem.button.HeaderActionSpec
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.library.NovelLibraryUiState

@Composable
internal fun NovelActionRow(novel: NovelDetailResponse, library: NovelLibraryUiState,
    onAction: (NovelDetailAction) -> Unit) {
    val member = library.inLibrary
    val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = ContentAlpha.DISABLED)
    val heart = if (member) {
        HeaderActionSpec(stringResource(R.string.novel_in_library_label), Icons.Filled.Favorite,
            MaterialTheme.colorScheme.primary)
    } else {
        HeaderActionSpec(stringResource(R.string.novel_add_to_library_label), Icons.Outlined.FavoriteBorder, inactive)
    }

    val command = if (member) NovelLibraryAction.RemoveFromLibrary else NovelLibraryAction.Add
    val manage = { onAction(NovelDetailAction.Library(NovelLibraryAction.Manage)) }
    val label = if (novel.ratingCount > 0) stringResource(R.string.novel_reviews_rating_label, novel.averageRating)
        else stringResource(R.string.common_reviews_title)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
        HeaderAction(heart.copy(enabled = !library.busy, longClick = manage.takeIf { member },
            longClickLabel = stringResource(R.string.novel_manage_shelves_description).takeIf { member }), {
            onAction(NovelDetailAction.Library(command))
        }, Modifier.weight(1f))

        HeaderAction(HeaderActionSpec(label, Icons.Outlined.StarOutline, inactive), {
            onAction(NovelDetailAction.OpenReviews)
        }, Modifier.weight(1f))
    }
}
