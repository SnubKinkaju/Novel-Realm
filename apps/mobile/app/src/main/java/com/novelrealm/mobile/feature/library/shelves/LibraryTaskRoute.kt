package com.novelrealm.mobile.feature.library.shelves

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
enum class LibraryTask { Manage, File, Filters, Display, Destination }

@Serializable
data class LibraryTaskRoute(val task: LibraryTask) {
    companion object {
        val Manage = LibraryTaskRoute(LibraryTask.Manage)
    }
}

data class LibraryTaskNavigation(val onBack: () -> Unit, val onOpen: (LibraryTask) -> Unit)
