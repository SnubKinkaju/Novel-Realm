// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.novel.header

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.sheet.NovelSite
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.novel.rememberCoverRequest
import kotlinx.coroutines.launch

private const val BACKDROP_OPACITY = 0.2f
private const val WIDE_COVER_WIDTH = 0.65f
private const val SECONDARY_OPACITY = 0.78f
private const val SOURCE_SEPARATOR = "•"

/**
 * What the header of a novel shows, whether the server keeps the novel or only its site lists it, the cover of a site
 * asked with the [coverHeaders] of its source, and the [source] named after the status, as in Mihon.
 */
internal data class NovelFacts(val key: String, val title: String, val author: String, val status: NovelStatus,
    val coverUrl: String?, val coverHeaders: Map<String, String> = emptyMap(), val source: SourceLine? = null)

/** The name of the source of a novel, and whether the member added its extension, which Mihon warns of otherwise. */
internal data class SourceLine(val name: String, val installed: Boolean = true)

internal fun NovelDetailResponse.facts(site: NovelSite?) = NovelFacts(id.toString(), title, author, status,
    coverImageUrl, site?.coverHeaders.orEmpty(), site?.let { SourceLine(it.name, it.installed) })

@Composable
internal fun NovelHeader(novel: NovelFacts, topPadding: Dp, search: (String) -> Unit, wide: Boolean = false) {
    var coverOpen by rememberSaveable(novel.key) { mutableStateOf(false) }
    val background = MaterialTheme.colorScheme.background
    val backdrop = resolveImageUrl(novel.coverUrl)?.let { rememberCoverRequest(it, novel.coverHeaders) }

    Box(Modifier.fillMaxWidth()) {
        AsyncImage(backdrop, null, Modifier.matchParentSize().drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, background)))
        }.blur(4.dp).alpha(BACKDROP_OPACITY), contentScale = ContentScale.Crop)

        val inset = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = topPadding + 16.dp)

        if (wide) {
            Column(inset, horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HeaderCover(novel, Modifier.fillMaxWidth(WIDE_COVER_WIDTH)) { coverOpen = true }
                NovelIdentity(novel, search, centered = true)
            }
        } else {
            Row(inset, horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                HeaderCover(novel, Modifier.width(100.dp).align(Alignment.Top)) { coverOpen = true }
                NovelIdentity(novel, search)
            }
        }
    }

    if (coverOpen) Dialog(onDismissRequest = { coverOpen = false }) {
        HeaderCover(novel, Modifier.fillMaxWidth()) { coverOpen = false }
    }
}

@Composable
private fun HeaderCover(novel: NovelFacts, modifier: Modifier = Modifier, onClick: () -> Unit) {
    NovelCover(novel.coverUrl, stringResource(R.string.novel_cover_description),
        modifier.clickable(onClick = onClick),
        CoverFrame(shape = MaterialTheme.shapes.extraSmall, fallbackTitle = novel.title, artworkKey = novel.key,
            headers = novel.coverHeaders))
}

@Composable
private fun NovelIdentity(novel: NovelFacts, search: (String) -> Unit, centered: Boolean = false) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val titleLabel = stringResource(R.string.novel_title_label)
    val authorLabel = stringResource(R.string.novel_author_label)
    val unknownAuthor = stringResource(R.string.novel_unknown_author_label)
    val copy = { label: String, value: String ->
        scope.launch { clipboard.setClipEntry(ClipData.newPlainText(label, value).toClipEntry()) }
    }

    val author = novel.author.ifBlank { unknownAuthor }
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = alignment) {
        Text(novel.title, style = MaterialTheme.typography.titleLarge,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.combinedClickable(onClick = { search(novel.title) },
                onLongClick = { copy(titleLabel, novel.title) }))
        Spacer(Modifier.height(2.dp))
        HeaderFact(Icons.Outlined.PersonOutline, author, Modifier.combinedClickable(enabled = novel.author.isNotBlank(),
            onClick = { search(author) }, onLongClick = { copy(authorLabel, author) }))
        Spacer(Modifier.height(2.dp))
        StatusLine(novel.status, novel.source)
    }
}

/** Mihon's line of the status and of the source, with a warning before a source that is not installed. */
@Composable
private fun StatusLine(status: NovelStatus, source: SourceLine?) {
    Row(Modifier.alpha(SECONDARY_OPACITY), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(statusIcon(status), null, Modifier.size(16.dp))
        Text(stringResource(statusLine(status)), style = MaterialTheme.typography.titleSmall, maxLines = 1)

        if (source == null) return@Row

        Text(SOURCE_SEPARATOR, style = MaterialTheme.typography.titleSmall)

        if (!source.installed) {
            Icon(Icons.Filled.Warning, stringResource(R.string.novel_source_not_installed_description),
                Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
        }

        Text(source.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HeaderFact(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Row(modifier.alpha(SECONDARY_OPACITY), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

internal fun statusIcon(status: NovelStatus): ImageVector = when (status) {
    NovelStatus.COMPLETED -> Icons.Filled.DoneAll
    NovelStatus.ONGOING -> Icons.Outlined.Schedule
    NovelStatus.UNKNOWN_DEFAULT_OPEN_API -> Icons.AutoMirrored.Filled.MenuBook
}

internal fun statusLine(status: NovelStatus): Int = when (status) {
    NovelStatus.COMPLETED -> R.string.novel_status_completed
    NovelStatus.ONGOING -> R.string.novel_status_ongoing
    NovelStatus.UNKNOWN_DEFAULT_OPEN_API -> R.string.novel_status_unknown
}
