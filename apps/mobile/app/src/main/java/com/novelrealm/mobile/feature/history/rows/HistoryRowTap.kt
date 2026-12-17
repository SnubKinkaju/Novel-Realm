package com.novelrealm.mobile.feature.history.rows

import com.novelrealm.mobile.core.data.history.HistoryWithRelations

/** A tap on a row of History. */
sealed interface HistoryRowTap {
    data class Resume(val history: HistoryWithRelations) : HistoryRowTap
    data class Cover(val novelId: Long) : HistoryRowTap
    data class Delete(val history: HistoryWithRelations) : HistoryRowTap
    data class Favorite(val novelId: Long) : HistoryRowTap
}
