package com.novelrealm.mobile.feature.quote.myquotes

import kotlinx.serialization.Serializable

@Serializable
data object MyQuotesRoute

data class MyQuotesNavigation(
    val onBack: () -> Unit,
    val onOpenPassage: (novelId: Long, chapterId: Long, blockIndex: Int) -> Unit,
)
