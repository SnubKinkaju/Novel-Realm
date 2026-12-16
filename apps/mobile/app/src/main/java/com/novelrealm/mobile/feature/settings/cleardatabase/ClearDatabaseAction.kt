package com.novelrealm.mobile.feature.settings.cleardatabase

internal sealed interface ClearDatabaseAction {
    data class Toggle(val sourceId: Long) : ClearDatabaseAction

    data object SelectAll : ClearDatabaseAction

    data object InvertSelection : ClearDatabaseAction

    data class SetKeepRead(val keep: Boolean) : ClearDatabaseAction

    data object ShowConfirmation : ClearDatabaseAction

    data object HideConfirmation : ClearDatabaseAction

    data object Clear : ClearDatabaseAction

    data class NoticeShown(val id: String) : ClearDatabaseAction
}
