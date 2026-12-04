package com.novelrealm.mobile.ui.reader.chapter.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val ReaderTopBarHeight = 56.dp

private const val FULL_PERCENT = 100f
private const val BAR_OPACITY = 0.96f

data class ReaderBarsContent(
    val title: String,
    val subtitle: String,
    /** The reading percentage, or a negative value until the page is measured. */
    val percent: Int,
    val isFavorite: Boolean,
    val settingsOpen: Boolean,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
)

data class ReaderBarsActions(
    val onBack: () -> Unit,
    val onToggleSettings: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onOpenPrevious: () -> Unit,
    val onOpenNext: () -> Unit,
    val onSeek: (Float) -> Unit,
)

/** The share of the chapter read, from 0 to 1, with an unmeasured page counting as its top. */
fun percentFraction(percent: Int): Float = percent.coerceAtLeast(0) / FULL_PERCENT

/** The top bar, underlined by a thin progress line: where the reader stands shows without opening the bottom bar. */
@Composable
fun ReaderTopBar(
    visible: Boolean,
    content: ReaderBarsContent,
    actions: ReaderBarsActions,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = BAR_OPACITY),
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .statusBarsPadding()
                        .height(ReaderTopBarHeight)
                        .fillMaxWidth(),
                ) {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }

                    TopBarTitle(content = content, modifier = Modifier.weight(1f))
                    IconButton(onClick = actions.onToggleSettings) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = "Réglages de lecture",
                            tint = tint(content.settingsOpen),
                        )
                    }

                    BookmarkButton(isFavorite = content.isFavorite, onClick = actions.onToggleFavorite)
                }

                ProgressHairline(percent = content.percent)
            }
        }
    }
}

@Composable
fun ReaderBottomBar(
    visible: Boolean,
    content: ReaderBarsContent,
    actions: ReaderBarsActions,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = BAR_OPACITY),
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = actions.onOpenPrevious, enabled = content.hasPrevious) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Chapitre précédent")
                    }

                    Slider(
                        value = percentFraction(content.percent),
                        onValueChange = actions.onSeek,
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(onClick = actions.onOpenNext, enabled = content.hasNext) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Chapitre suivant")
                    }
                }

                Text(
                    text = "${content.percent.coerceAtLeast(0)} %",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun TopBarTitle(content: ReaderBarsContent, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = content.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = content.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun BookmarkButton(isFavorite: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
            contentDescription = if (isFavorite) "Retirer le signet" else "Ajouter un signet",
            tint = tint(isFavorite),
        )
    }
}

@Composable
@ReadOnlyComposable
private fun tint(active: Boolean): Color =
    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

@Composable
private fun ProgressHairline(percent: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(percentFraction(percent))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}
