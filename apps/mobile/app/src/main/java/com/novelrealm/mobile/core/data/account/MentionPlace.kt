package com.novelrealm.mobile.core.data.account

sealed interface MentionPlace {
    val replyTo: Long?

    data class Chapter(val chapterId: Long, override val replyTo: Long? = null) : MentionPlace

    data class Passage(val chapterId: Long, val blockIndex: Int, override val replyTo: Long? = null) : MentionPlace
}
