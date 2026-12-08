package com.novelrealm.mobile.feature.reader.reactors

import com.novelrealm.mobile.core.ui.comment.reaction.ReactorsDetails

/** The message whose reactions the sheet lists, null when it is closed, and what is known of who reacted. */
data class ReactorsUiState(
    val commentId: Long? = null,
    val passage: Boolean = false,
    val details: ReactorsDetails = ReactorsDetails(),
)
