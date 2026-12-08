package com.novelrealm.mobile.feature.socialfeed.composer

import android.graphics.Bitmap
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.passage.CardPassage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The composer of the Fil, full screen. [quoteId] and [passage], the JSON of a [CardPassage], open it with that card
 * attached, as La Forge's « Publier » does; [outboxKey] opens the failed post of the outbox with that key, as a tap on
 * its row in the Fil does.
 */
@Serializable
data class ComposerRoute(val quoteId: Long? = null, val passage: String? = null, val outboxKey: String? = null) :
    NavKey {
    internal val card: Pair<Long, CardPassage>? get() =
        if (quoteId != null && passage != null) quoteId to Json.decodeFromString<CardPassage>(passage) else null

    companion object {
        fun withCard(quoteId: Long, passage: CardPassage) = ComposerRoute(quoteId, Json.encodeToString(passage))
    }
}

/**
 * Where the composer leads: back, and La Forge on the attached card. [printCard] prints a card of the member as they
 * designed it, [width] pixels wide, which La Forge owns. [published] leaves once the post is on its way: back, or to
 * the Fil itself when the composer came from La Forge.
 */
data class ComposerNavigation(
    val back: () -> Unit,
    val editCard: (Long, CardPassage) -> Unit,
    val printCard: suspend (passage: CardPassage, quoteId: Long, width: Int) -> Bitmap?,
    val published: () -> Unit = back,
)
