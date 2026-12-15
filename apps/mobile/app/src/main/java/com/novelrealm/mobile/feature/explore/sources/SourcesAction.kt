package com.novelrealm.mobile.feature.explore.sources

import com.novelrealm.mobile.core.data.source.sources.SourceEntry

sealed interface SourcesAction {

    /** A long press: the dialog that pins or hides [source]. */
    data class ShowOptions(val source: SourceEntry) : SourcesAction

    data object CloseOptions : SourcesAction

    data class TogglePin(val sourceId: Long) : SourcesAction

    data class Hide(val sourceId: Long) : SourcesAction
}
