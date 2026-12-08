package com.novelrealm.mobile.feature.library.resume

import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The resume targets of the visible covers, asked one novel at a time. A change of the visible covers, as during a
 * fling, never cancels the request under way: the running loop picks the newly visible novels up after it.
 */
internal class CoverResumes(
    private val scope: CoroutineScope,
    private val resolve: suspend (Long) -> ApiResult<NovelResumeResponse>,
    private val onTarget: (Long, ResumeChapter?) -> Unit,
) {
    private val checked = mutableSetOf<Long>()
    private val failed = mutableSetOf<Long>()
    private var visible = emptySet<Long>()
    private var loading: Job? = null

    fun show(ids: Set<Long>) {
        if (visible == ids) return

        visible = ids
        failed.clear()
        load()
    }

    fun refresh() {
        loading?.cancel()
        checked.clear()
        failed.clear()
        load()
    }

    private fun load() {
        if (loading?.isActive == true) return

        loading = scope.launch {
            while (true) {
                val id = visible.firstOrNull { it !in checked && it !in failed } ?: break
                val result = resolve(id)

                if (result is ApiResult.Success) {
                    checked.add(id)
                    onTarget(id, result.data.target.takeIf { result.data.mode == ResumeMode.RESUME })
                } else failed.add(id)
            }
        }
    }
}
