package com.novelrealm.mobile.core.ui.novel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The reading statuses of a followed novel (`ReadingStatus` on the server), in display order. The library and the novel
 * page share them so that their labels, icons and order cannot diverge.
 */
enum class ReadingStatus(
    val id: String,
    val label: String,
    val icon: ImageVector,
) {
    PLAN_TO_READ("PLAN_TO_READ", "À lire", Icons.Filled.Bookmarks),
    READING("READING", "En cours", Icons.AutoMirrored.Filled.MenuBook),
    PAUSED("PAUSED", "En pause", Icons.Filled.PauseCircle),
    COMPLETED("COMPLETED", "Terminé", Icons.Filled.TaskAlt);

    companion object {
        fun fromId(id: String?): ReadingStatus? = entries.firstOrNull { it.id == id }
    }
}
