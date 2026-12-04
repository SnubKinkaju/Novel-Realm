package com.novelrealm.mobile.feature.quote.myquotes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.date.dateLabel

/** The next page is asked for when the last visible card comes this close to the end of the list. */
private const val LOAD_MORE_DISTANCE = 3
private const val LOADING_MORE_KEY = "loadingMore"
private const val OPENING_QUOTE_MARK = "“"
private const val CARD_ALPHA = 0.45f
private const val QUOTE_MARK_ALPHA = 0.55f
private const val DELETE_ICON_ALPHA = 0.7f

@Composable
internal fun QuoteList(
    uiState: MyQuotesUiState,
    onAction: (MyQuotesAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val currentOnAction by rememberUpdatedState(onAction)

    LaunchedEffect(listState, uiState.quotes.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { last ->
                if (last != null && last >= uiState.quotes.size - LOAD_MORE_DISTANCE) {
                    currentOnAction(MyQuotesAction.LoadMore)
                }
            }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        items(items = uiState.quotes, key = { it.id }) { quote ->
            QuoteCard(
                quote = quote,
                onOpenPassage = { onAction(MyQuotesAction.OpenPassage(quote)) },
                onDelete = { onAction(MyQuotesAction.Delete(quote)) },
            )
        }

        if (uiState.isLoadingMore) {
            item(key = LOADING_MORE_KEY) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun QuoteCard(quote: QuoteResponse, onOpenPassage: () -> Unit, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CARD_ALPHA),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = OPENING_QUOTE_MARK,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary.copy(alpha = QUOTE_MARK_ALPHA),
                modifier = Modifier.height(28.dp),
            )

            Spacer(Modifier.height(6.dp))
            Text(
                text = quote.quotedText,
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                lineHeight = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(16.dp))
            QuoteFooter(quote = quote, onOpenPassage = onOpenPassage, onDeleteRequest = { confirmDelete = true })
        }
    }

    if (confirmDelete) {
        DeleteQuoteDialog(
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun QuoteFooter(quote: QuoteResponse, onOpenPassage: () -> Unit, onDeleteRequest: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val cover = resolveImageUrl(quote.novelCoverUrl)

        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 28.dp, height = 40.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )

            Spacer(Modifier.width(10.dp))
        }

        QuoteReference(
            quote = quote,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenPassage)
                .padding(vertical = 2.dp),
        )

        Icon(
            Icons.Outlined.Delete,
            contentDescription = "Supprimer la citation",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DELETE_ICON_ALPHA),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onDeleteRequest)
                .padding(8.dp)
                .size(18.dp),
        )
    }
}

@Composable
private fun QuoteReference(quote: QuoteResponse, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = quote.novelTitle,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = chapterLabel(quote),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun chapterLabel(quote: QuoteResponse): String {
    val date = dateLabel(quote.createdAt)
    val chapter = "Chapitre ${quote.chapterNumber}"

    return if (date.isBlank()) chapter else "$chapter · $date"
}

@Composable
private fun DeleteQuoteDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retirer cette citation ?") },
        text = { Text("Elle disparaîtra de ta collection. C'est définitif.") },
        confirmButton = {
            Text(
                text = "Retirer",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onConfirm)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        },
        dismissButton = {
            Text(
                text = "Annuler",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        },
    )
}
