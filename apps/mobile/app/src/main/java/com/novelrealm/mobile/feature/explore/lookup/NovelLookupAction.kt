package com.novelrealm.mobile.feature.explore.lookup

sealed interface NovelLookupAction {

    data object LoadMore : NovelLookupAction

    data object Retry : NovelLookupAction
}
