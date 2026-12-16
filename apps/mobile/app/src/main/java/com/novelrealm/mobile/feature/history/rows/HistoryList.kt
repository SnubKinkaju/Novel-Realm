// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, HistoryScreenContent of
// app/src/main/java/eu/kanade/presentation/history/HistoryScreen.kt.
// Modified for Novel Realm: the kit's fast scroller and day headers; the time read in the phone's format.
package com.novelrealm.mobile.feature.history.rows

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.date.rememberDatePatterns
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import java.time.Instant

/** The readings under the header of their day, « Aujourd'hui », « Hier » or the date, newest first. */
@Composable
internal fun HistoryList(rows: List<HistoryUiModel>, list: LazyListState, onTap: (HistoryRowTap) -> Unit,
    modifier: Modifier = Modifier) {
    val localDay = rememberLocalDay()
    val time = rememberDatePatterns().time

    VerticalFastScroller(list, modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            items(rows, key = { it.key }, contentType = { if (it is HistoryUiModel.Header) "header" else "item" }) {
                when (it) {
                    is HistoryUiModel.Header -> ListGroupHeader(relativeDayLabel(it.readAt.toJava(), localDay)
                        .resolve(), Modifier.animateItem())
                    is HistoryUiModel.Item -> HistoryItem(it.item,
                        it.item.readAt.toJava().atZone(localDay.zone).toLocalTime().format(time), onTap,
                        Modifier.animateItem())
                }
            }
        }
    }
}

private fun kotlin.time.Instant.toJava(): Instant = Instant.ofEpochMilli(toEpochMilliseconds())
