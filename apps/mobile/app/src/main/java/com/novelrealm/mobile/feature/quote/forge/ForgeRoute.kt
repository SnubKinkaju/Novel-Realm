package com.novelrealm.mobile.feature.quote.forge

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.cardprint.composition.CardCatalogue
import com.novelrealm.mobile.core.data.cardprint.composition.CardWording
import com.novelrealm.mobile.core.data.cardprint.printing.CardFonts
import com.novelrealm.mobile.core.data.cardprint.printing.CardPrinter
import com.novelrealm.mobile.core.data.cardprint.printing.SceneBuilder
import com.novelrealm.mobile.core.data.cardprint.printing.SceneInput
import com.novelrealm.mobile.core.data.cardprint.printing.ScenePictures
import com.novelrealm.mobile.core.data.cardprint.thumbnail.QuoteThumbnails
import com.novelrealm.mobile.core.data.cardprint.thumbnail.ThumbnailRequest
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * La Forge, the editor of a quote card. [passage] is the JSON of a [CardPassage] and [anchor] the JSON of the
 * `CreateQuoteRequest` the forge posts itself when it opens on a selection of the reader. [fromComposer] opens it on
 * the card a post carries: its “Publish” would lead back where the reader comes from, so it is hidden. [design] is
 * the JSON of the card the server keeps, which the forge opens on when this device has none.
 */
@Serializable
data class ForgeRoute(
    val passage: String,
    val quoteId: Long? = null,
    val postId: Long? = null,
    val chapterId: Long? = null,
    val anchor: String? = null,
    val fromComposer: Boolean = false,
    val design: String? = null,
) : NavKey {
    companion object {
        fun from(source: CardSource): ForgeRoute = ForgeRoute(
            Json.encodeToString(source.passage), source.quoteId, source.postId, source.chapterId,
            source.anchor?.let { Json.encodeToString(it) },
            design = source.design?.let { Json.encodeToString(QuoteCard.serializer(), it) },
        )
    }
}

/**
 * Where the Forge leads: back, to a published post, and to the composer with the card; null hides “Publish”.
 * [onSaved] closes it once “Save” saved the card, with the notice the screen under it shows.
 */
data class ForgeNavigation(val onBack: () -> Unit, val onOpenPost: (Long) -> Unit,
    val onCompose: ((Long, CardPassage) -> Unit)? = null, val onSaved: (notice: String) -> Unit = { onBack() }) {
    companion object {
        /**
         * Prints the cards of the member's quotes as they designed them, for a place outside the forge such as the
         * composer; [account] is the member's, `id/<id>`.
         */
        fun cardPrinter(media: CardMediaRepository, account: String?): suspend (CardPassage, Long, Int) -> Bitmap? {
            val thumbnails = QuoteThumbnails.create(media, account)

            return { passage, quoteId, width -> thumbnails.print(ThumbnailRequest(passage, width, null, quoteId)) }
        }

        /**
         * Prints a card as its author designed it, signed by their pseudo: the one saved on this device when the
         * [account] is theirs, else the design the server keeps, carried by the [CardSource], else the default card.
         */
        fun sourcePrinter(media: CardMediaRepository, account: String?): suspend (CardSource, String?, Int) -> Bitmap? {
            val thumbnails = QuoteThumbnails.create(media, account)

            return { source, signature, width ->
                thumbnails.print(ThumbnailRequest(source.passage, width, signature, source.quoteId,
                    design = source.design, photoUrl = source.photoUrl))
            }
        }

        /** The default card of a passage, [width] pixels wide, for the places that show a quote without its design. */
        internal fun preview(resources: Resources, passage: CardPassage, width: Int): Bitmap? {
            val builder = SceneBuilder(CardCatalogue.open(resources.assets), CardFonts(resources.assets),
                CardWording(resources))
            val card = QuoteCard(look = CardLook(CardTemplateId.VOILE))
            val scene = builder.build(SceneInput(card, passage, null, ScenePictures()))

            return CardPrinter().print(scene, width)
        }
    }
}
