package com.novelrealm.mobile.feature.reader.reactors

sealed interface ReactorsAction {
    /** Opens who reacted to a message: an end-of-chapter comment, or a comment of a passage when [passage]. */
    data class Open(val commentId: Long, val passage: Boolean) : ReactorsAction

    data object Retry : ReactorsAction

    data object Close : ReactorsAction
}
