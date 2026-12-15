// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.header

import android.content.ClipData
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.WrappingRow
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import kotlinx.coroutines.launch

@Composable
internal fun NovelDescriptionSection(novel: NovelDetailResponse, initiallyExpanded: Boolean = false,
    search: (GenreResponse) -> Unit) {
    NovelDescriptionSection(NovelAbout(novel.id.toString(), novel.description, novel.genres.map { it.name }),
        initiallyExpanded) { name -> novel.genres.firstOrNull { it.name == name }?.let(search) }
}

/** The description of a novel and the names of its genres, from the server or from its site. */
internal data class NovelAbout(val key: String, val description: String, val genres: List<String>)

@Composable
internal fun NovelDescriptionSection(novel: NovelAbout, initiallyExpanded: Boolean = false, search: (String) -> Unit) {
    var expanded by rememberSaveable(novel.key) { mutableStateOf(initiallyExpanded) }
    Column(Modifier.fillMaxWidth()) {
        DescriptionText(novel.description, expanded) { expanded = !expanded }

        if (novel.genres.isNotEmpty()) GenreChips(novel.genres, expanded, search)
    }
}

@Composable
private fun DescriptionText(description: String, expanded: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)
        .animateContentSize().clipToBounds().clickable(onClick = onClick)) {
        Text(description.ifBlank { stringResource(R.string.novel_description_empty) },
            Modifier.padding(bottom = if (expanded) 24.dp else 0.dp),
            color = LocalContentColor.current.copy(alpha = ContentAlpha.SECONDARY),
            style = MaterialTheme.typography.bodyMedium,
            minLines = if (expanded) 1 else 3, maxLines = if (expanded) Int.MAX_VALUE else 3)
        DescriptionChevron(expanded, Modifier.align(Alignment.BottomCenter))

    }
}

@Composable
private fun DescriptionChevron(expanded: Boolean, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxWidth().height(24.dp)
        .background(Brush.verticalGradient(listOf(Color.Transparent, background))),
        contentAlignment = Alignment.Center) {
        Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            stringResource(if (expanded) R.string.novel_description_collapse_description
                else R.string.novel_description_expand_description),
            Modifier.background(Brush.radialGradient(listOf(background, Color.Transparent))))
    }
}

@Composable
private fun GenreChips(genres: List<String>, expanded: Boolean, search: (String) -> Unit) {
    val spacing = Arrangement.spacedBy(4.dp)
    val modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp).animateContentSize()

    if (expanded) {
        WrappingRow(4.dp, modifier.padding(horizontal = 16.dp)) { genres.forEach { GenreChip(it, search) } }
    } else {
        LazyRow(modifier, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = spacing) {
            items(genres) { GenreChip(it, search) }
        }
    }
}

@Composable
private fun GenreChip(genre: String, search: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val genreLabel = stringResource(R.string.novel_genre_label)
    Box {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            SuggestionChip(onClick = { open = true }, modifier = Modifier.padding(vertical = 4.dp),
                label = { Text(genre, style = MaterialTheme.typography.bodySmall) })
        }

        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.common_search)) }, onClick = {
                open = false
                search(genre)
            })

            DropdownMenuItem(text = { Text(stringResource(R.string.novel_copy_genre_label)) },
                onClick = {
                    open = false
                    scope.launch { clipboard.setClipEntry(ClipData.newPlainText(genreLabel, genre).toClipEntry()) }
                })
        }
    }
}
