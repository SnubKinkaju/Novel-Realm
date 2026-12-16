// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/
// BrowseSourceScreen.kt (the dialogs of the long press).
// Modified for Novel Realm: no dialog to remove a novel, the notice of its removal offering to undo it instead.
package com.novelrealm.mobile.feature.explore.favorite

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.category.ChangeCategoryActions
import com.novelrealm.mobile.core.ui.category.ChangeCategoryDialog
import com.novelrealm.mobile.core.ui.category.DuplicateNovelActions
import com.novelrealm.mobile.core.ui.category.DuplicateNovelDialog

/** Mihon's dialog of the long press: the duplicates of the novel, or the categories it joins the library in. */
@Composable
fun FavoriteDialog(question: FavoriteQuestion, events: FavoriteEvents, modifier: Modifier = Modifier) {
    when (question) {
        is FavoriteQuestion.Duplicates -> DuplicateNovelDialog(question.duplicates, DuplicateNovelActions(
            onDismissRequest = events.onDismiss,
            onConfirm = { events.onAddDuplicate(question) },
            onOpenNovel = events.onOpenNovel,
            onMigrate = { events.onMigrate(it, question.novel.id) },
        ), modifier)
        is FavoriteQuestion.Categories -> ChangeCategoryDialog(question.selection, ChangeCategoryActions(
            onDismissRequest = events.onDismiss,
            onEditCategories = events.onEditCategories,
            onConfirm = { include, _ -> events.onChoose(question, include) },
        ), modifier)
    }
}

/** The notice of a novel that left the library, which [undo] puts back; [shown] once it is gone. */
fun removalNotices(prompt: FavoritePrompt, undo: () -> Unit, shown: () -> Unit): NrNoticeQueue {
    val removed = prompt.removed ?: return NrNoticeQueue(emptyList()) { _, _ -> }
    val notice = NrNotice("removed/${removed.id}", UiText.Resource(R.string.explore_removed_from_library_message),
        UiText.Resource(R.string.common_undo))

    return NrNoticeQueue(listOf(notice)) { _, result -> if (result == NrNoticeResult.Performed) undo() else shown() }
}
