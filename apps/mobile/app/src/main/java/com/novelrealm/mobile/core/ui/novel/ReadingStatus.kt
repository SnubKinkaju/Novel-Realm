package com.novelrealm.mobile.core.ui.novel

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.R

/**
 * The reading statuses of a followed novel (`ReadingStatus` on the server), in display order. The library and the novel
 * page share them so that their labels, icons and order cannot diverge.
 */
enum class ReadingStatus(
    val id: String,
    @param:StringRes val label: Int,
    val icon: ImageVector,
) {
    PLAN_TO_READ("PLAN_TO_READ", R.string.ui_reading_status_planned_label, Icons.Filled.Bookmarks),
    READING("READING", R.string.ui_reading_status_reading_label, Icons.AutoMirrored.Filled.MenuBook),
    PAUSED("PAUSED", R.string.ui_reading_status_paused_label, Icons.Filled.PauseCircle),
    COMPLETED("COMPLETED", R.string.ui_reading_status_completed_label, Icons.Filled.TaskAlt);

    companion object {
        fun fromId(id: String?): ReadingStatus? = entries.firstOrNull { it.id == id }
    }
}
