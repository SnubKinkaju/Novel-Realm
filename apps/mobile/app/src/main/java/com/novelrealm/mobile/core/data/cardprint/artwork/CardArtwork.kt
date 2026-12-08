package com.novelrealm.mobile.core.data.cardprint.artwork

import android.graphics.Bitmap
import android.net.Uri
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.quotecard.CardPhotoStore
import com.novelrealm.mobile.core.data.quotecard.CardPicture
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import java.io.IOException

/** A photo the reader imported, under the id the cards refer to it by. */
internal data class CardPhoto(val id: String, val bitmap: Bitmap)

/** The pictures a card can show: the cover of the novel and the photos the reader imported on this device. */
internal class CardArtwork(private val media: CardMediaRepository, private val photos: CardPhotoStore) {
    var cover: Bitmap? = null
    private var imported: CardPhoto? = null

    suspend fun importPhoto(uri: Uri): CardPhoto? = try {
        media.image(uri)?.let { bitmap -> CardPhoto(media.prepare { photos.keep(bitmap) }, bitmap) }
            ?.also { imported = it }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** The photo of the card, or null when it is the cover or when this device no longer has it. */
    suspend fun photo(picture: CardPicture): CardPhoto? {
        val id = picture.photo?.takeIf { picture.source == PictureSource.PHOTO } ?: return null
        val cached = imported?.takeIf { it.id == id }

        return cached ?: media.prepare { photos.file(id) }?.let { media.image(it) }?.let { CardPhoto(id, it) }
            ?.also { imported = it }
    }

    /** The picture the card draws: its photo when there is one, else the cover. */
    suspend fun image(picture: CardPicture): Bitmap? = photo(picture)?.bitmap ?: cover
}
