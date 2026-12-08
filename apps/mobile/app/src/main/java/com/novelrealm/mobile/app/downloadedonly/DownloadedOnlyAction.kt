package com.novelrealm.mobile.app.downloadedonly

sealed interface DownloadedOnlyAction {
    data class Change(val enabled: Boolean) : DownloadedOnlyAction
}
