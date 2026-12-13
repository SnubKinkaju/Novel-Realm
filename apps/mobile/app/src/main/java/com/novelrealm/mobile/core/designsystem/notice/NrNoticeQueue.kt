package com.novelrealm.mobile.core.designsystem.notice

import com.novelrealm.mobile.core.designsystem.text.UiText

data class NrNotice(val id: String, val message: UiText, val actionLabel: UiText? = null) {
    constructor(id: String, message: String, actionLabel: String? = null) :
        this(id, UiText.Raw(message), actionLabel?.let(UiText::Raw))

    internal val messageLines: Int get() = if (actionLabel == null) 2 else 1
    internal val durationMillis: Long get() = if (actionLabel == null) 4_000L else 6_000L
}

enum class NrNoticeResult { Performed, Expired, Dismissed }

data class NrNoticeQueue(val pending: List<NrNotice>, val onResult: (String, NrNoticeResult) -> Unit) {
    internal fun next(completed: Collection<String>): NrNotice? = pending.firstOrNull { it.id !in completed }
}
