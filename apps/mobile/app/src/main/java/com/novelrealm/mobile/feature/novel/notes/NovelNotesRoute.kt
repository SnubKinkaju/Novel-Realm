package com.novelrealm.mobile.feature.novel.notes

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The notes of the novel [novelId], which the member keeps on the novel's page. */
@Serializable
data class NovelNotesRoute(val novelId: Long) : NavKey

/** Where the notes lead: back to the novel. */
data class NovelNotesNavigation(val onBack: () -> Unit)
