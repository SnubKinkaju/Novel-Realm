package com.novelrealm.mobile.core.data.account

import com.novelrealm.mobile.core.data.anchor.AnchorTrio

sealed interface MentionPlace {
    val replyTo: Long?

    data class Chapter(val chapterId: Long, override val replyTo: Long? = null) : MentionPlace

    /** The thread of the paragraph at [blockIndex], named by its [anchor] when the app hashed it. */
    data class Passage(
        val chapterId: Long,
        val blockIndex: Int,
        override val replyTo: Long? = null,
        val anchor: AnchorTrio? = null,
    ) : MentionPlace
}
