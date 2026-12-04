package com.novelrealm.mobile.feature.explore.filters

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.mobile.core.designsystem.selection.selectionStyle

private const val ALL_GENRES_KEY = "all"

@Composable
internal fun GenreRow(
    genres: List<GenreResponse>,
    selectedGenreId: Long?,
    onGenreSelect: (Long?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = ALL_GENRES_KEY) {
            GenreChip(
                label = "Tous",
                selected = selectedGenreId == null,
                onClick = { onGenreSelect(null) },
            )
        }

        items(items = genres.distinctBy { it.id }, key = { it.id }) { genre ->
            GenreChip(
                label = genre.name,
                selected = genre.id == selectedGenreId,
                onClick = { onGenreSelect(genre.id) },
            )
        }
    }
}

@Composable
private fun GenreChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val style = selectionStyle(selected)
    Surface(
        color = style.container,
        shape = shape,
        modifier = Modifier.border(1.dp, style.border, shape),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = style.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}
