package com.novelrealm.mobile.feature.inbox.mycomments

import com.novelrealm.client.model.MyCommentResponse

sealed interface MyCommentsAction {

    data object Retry : MyCommentsAction

    data object LoadMore : MyCommentsAction

    data class Open(val comment: MyCommentResponse) : MyCommentsAction

    data class Delete(val comment: MyCommentResponse) : MyCommentsAction

    data object ActionErrorShown : MyCommentsAction
}
