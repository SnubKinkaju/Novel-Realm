package com.novelrealm.mobile.feature.novel.notes

/** What the notes screen asks: the text the member typed, written once the typing pauses and on leaving. */
sealed interface NovelNotesAction {
    data class Update(val notes: String) : NovelNotesAction
}
