package com.novelrealm.mobile.core.designsystem.notice

data class NrNotice(val id: String, val message: String, val actionLabel: String? = null) {
    internal val messageLines: Int get() = if (actionLabel == null) 2 else 1
    internal val durationMillis: Long get() = if (actionLabel == null) 4_000L else 6_000L
}

enum class NrNoticeResult { Performed, Expired, Dismissed }

data class NrNoticeQueue(val pending: List<NrNotice>, val onResult: (String, NrNoticeResult) -> Unit) {
    internal fun next(completed: Collection<String>): NrNotice? = pending.firstOrNull { it.id !in completed }
}
