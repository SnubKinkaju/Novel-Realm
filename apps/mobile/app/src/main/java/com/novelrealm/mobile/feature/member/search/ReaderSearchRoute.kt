package com.novelrealm.mobile.feature.member.search

import kotlinx.serialization.Serializable

@Serializable
data class ReaderSearchRoute(val query: String = "")

data class ReaderSearchNavigation(val onBack: () -> Unit, val onProfile: (Long) -> Unit,
    val onMessage: (Long) -> Unit, val onReport: (memberId: Long, pseudo: String) -> Unit)
