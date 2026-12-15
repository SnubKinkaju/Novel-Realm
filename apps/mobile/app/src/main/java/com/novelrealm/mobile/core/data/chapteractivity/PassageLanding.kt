package com.novelrealm.mobile.core.data.chapteractivity

import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.anchor.paragraph

/** Where the passage a chapter opens on, as a notification or a shared quote names it, lands in the text shown. */
sealed interface PassageLanding {

    /** On the paragraph at [block], which may have moved or changed since the passage, [anchor], was written. */
    data class Found(val block: Int, val anchor: StoredAnchor) : PassageLanding

    /** Nowhere: the passage left the text, and shows apart with what the server kept of it, [anchor]. */
    data class Moved(val anchor: StoredAnchor) : PassageLanding
}

/** A chapter with the hashes of its paragraphs, and where the passage it opens on landed, if it opens on one. */
data class PlacedChapter(val anchors: ChapterAnchors, val landing: PassageLanding? = null)

internal fun ChapterAnchors.land(anchor: StoredAnchor): PassageLanding =
    locate(anchor).paragraph?.let { PassageLanding.Found(it, anchor) } ?: PassageLanding.Moved(anchor)
