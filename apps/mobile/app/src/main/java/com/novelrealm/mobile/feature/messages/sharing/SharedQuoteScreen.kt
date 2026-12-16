package com.novelrealm.mobile.feature.messages.sharing

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val THUMBNAIL_PIXELS = 512
private const val LARGE_TEXT_SCALE = 1.5f

@Composable
internal fun SharedQuoteScreen(card: MessageShareResponse, render: (Resources, CardPassage, Int) -> Bitmap?,
    modifier: Modifier = Modifier, dispatcher: CoroutineDispatcher = Dispatchers.Default) {
    val excerpt = card.quoteText?.takeUnless { card.spoilerHidden } ?: return
    val assets = LocalResources.current
    val image = if (LocalDensity.current.fontScale >= LARGE_TEXT_SCALE) null else {
        val bitmap by produceState<Bitmap?>(null, card, render, dispatcher) {
            val passage = CardPassage(excerpt, card.novelId, card.novelTitle, card.coverUrl,
                card.chapterNumber ?: 0, "", novelRef = card.novelRef)
            value = withContext(dispatcher) {
                try { render(assets, passage, THUMBNAIL_PIXELS) } catch (_: IOException) { null }
            }
        }

        bitmap
    }

    if (image != null) Image(image.asImageBitmap(), "$excerpt · ${card.novelTitle}",
        modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height))
    else Column(modifier) {
        NrText(NrTextRole.Body, excerpt)
        NrText(NrTextRole.Label, card.novelTitle)
    }
}
