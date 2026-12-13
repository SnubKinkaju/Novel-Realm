package com.novelrealm.mobile.core.designsystem.veil

import androidx.annotation.StringRes
import com.novelrealm.mobile.R

/**
 * Why something a member wrote is veiled: it lies [Beyond] the viewer's reading and the server withheld it, or its
 * author marked it as a [Marked] spoiler and the app veils it although the viewer may read it.
 */
enum class NrVeilReason(@param:StringRes val label: Int) {
    Beyond(R.string.kit_spoiler_beyond_label),
    Marked(R.string.common_spoiler_label),
}

/**
 * The veil of an item, or null when it shows: the server's veil first, then its author's mark, never on the viewer's
 * own item. [revealed] lifts only the mark: what the server withheld has no text to show until it sends it, so a tap
 * that both asks the server and marks the item [revealed] opens it at once when the text arrives.
 */
fun veilOf(withheld: Boolean, marked: Boolean, mine: Boolean = false, revealed: Boolean = false): NrVeilReason? = when {
    mine -> null
    withheld -> NrVeilReason.Beyond
    marked && !revealed -> NrVeilReason.Marked
    else -> null
}
