package com.novelrealm.mobile.feature.settings.sync

/** What the member does with the sync line: ask for a sync now. */
internal sealed interface SyncLineAction {
    data object SyncNow : SyncLineAction
}
