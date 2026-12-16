package com.novelrealm.mobile.feature.novel.notes

/** The title of the novel and its notes as stored, null until the database answers. */
data class NovelNotesUiState(val title: String = "", val notes: String? = null)
