package com.novelrealm.mobile.core.ui.profilecard

import androidx.annotation.StringRes
import com.novelrealm.mobile.R

/** [label] is what the control shows, [action] what a tap does, as a screen reader and a held finger say it. */
enum class FollowRelation(@param:StringRes val label: Int, @param:StringRes val action: Int) {
    None(R.string.ui_follow_follow_label, R.string.ui_follow_follow_label),
    Request(R.string.ui_follow_follow_label, R.string.ui_follow_request_to_follow_label),
    FollowBack(R.string.ui_follow_follow_back_label, R.string.ui_follow_follow_back_label),
    Pending(R.string.ui_follow_pending_label, R.string.ui_follow_cancel_request_label),
    Following(R.string.ui_follow_following_label, R.string.ui_follow_unfollow_label),
}
