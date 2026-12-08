package com.novelrealm.mobile.feature.profile.quotes.actions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec

/** What the owner does with one quote of their grid, from its lifted menu or from TalkBack. */
enum class QuoteCommand(val label: String, val icon: ImageVector, val destructive: Boolean = false) {
    Pin("Épingler", Icons.Outlined.PushPin),
    Unpin("Désépingler", Icons.Outlined.PushPin),
    Publish("Publier", Icons.Outlined.Public),
    Withdraw("Retirer du Fil", Icons.Outlined.PublicOff),
    Send("Envoyer en message", Icons.AutoMirrored.Outlined.Send),
    MarkSpoiler("Marquer comme spoiler", Icons.Outlined.VisibilityOff),
    UnmarkSpoiler("Retirer le spoiler", Icons.Outlined.Visibility),
    Share("Partager", Icons.Outlined.Share),
    Select("Sélectionner", Icons.Outlined.CheckCircle),
    Delete("Supprimer", Icons.Outlined.Delete, destructive = true),
}

/**
 * What the menu needs to know of a quote: whether it is [published], whether it is the [pinned] card, whether the
 * owner still has the [quote] itself, which publishing, marking and deleting act on, and whether it is a [spoiler].
 */
data class QuoteFacts(val published: Boolean, val pinned: Boolean, val quote: Boolean, val spoiler: Boolean = false)

/**
 * The actions of a quote, in the order of its menu. Only a publication can be pinned, as the profile pins a post: an
 * unpublished quote offers « Publier » in its place, and no pin it could not take. A message carries only a quote the
 * owner still has.
 */
fun quoteCommands(facts: QuoteFacts): List<QuoteCommand> = buildList {
    addAll(publishingCommands(facts))

    if (facts.quote) addAll(keptQuoteCommands(facts))

    add(QuoteCommand.Share)
    add(QuoteCommand.Select)

    if (facts.quote) add(QuoteCommand.Delete)
}

/** The pin of a publication, then publishing or withdrawing the quote. */
private fun publishingCommands(facts: QuoteFacts): List<QuoteCommand> = listOfNotNull(
    when {
        facts.pinned -> QuoteCommand.Unpin
        facts.published -> QuoteCommand.Pin
        else -> null
    },
    when {
        facts.published -> QuoteCommand.Withdraw
        facts.quote -> QuoteCommand.Publish
        else -> null
    },
)

/** What only a quote the owner still has offers: sending it in a message, marking it a spoiler or not. */
private fun keptQuoteCommands(facts: QuoteFacts): List<QuoteCommand> =
    listOf(QuoteCommand.Send, if (facts.spoiler) QuoteCommand.UnmarkSpoiler else QuoteCommand.MarkSpoiler)

fun QuoteCommand.menuItem(onPick: (QuoteCommand) -> Unit): NrMenuItemSpec =
    NrMenuItemSpec(label, { onPick(this) }, icon, destructive = destructive)

/** The same actions on the tile, for TalkBack, so that they need no long press. */
fun QuoteCommand.accessibilityAction(onPick: (QuoteCommand) -> Unit): CustomAccessibilityAction =
    CustomAccessibilityAction(label) {
        onPick(this)
        true
    }
