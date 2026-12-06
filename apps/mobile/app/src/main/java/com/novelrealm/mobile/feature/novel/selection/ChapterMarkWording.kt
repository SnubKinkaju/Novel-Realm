package com.novelrealm.mobile.feature.novel.selection

fun markReadUpToLabel(chapterNumber: Int): String = "Marquer lus jusqu'au chapitre $chapterNumber inclus"

fun readFailure(chapterNumbers: List<Int>, read: Boolean): String {
    val state = if (read) "lu" else "non lu"

    return chapterNumbers.singleOrNull()?.let { "Le chapitre $it n'a pas pu être marqué $state. Réessayez." }
        ?: "${chapterNumbers.size} chapitres n'ont pas pu être marqués ${state}s. Réessayez."
}

fun bookmarkFailure(chapterNumbers: List<Int>): String =
    chapterNumbers.singleOrNull()?.let { "Le signet du chapitre $it n'a pas pu être enregistré. Réessayez." }
        ?: "${chapterNumbers.size} signets n'ont pas pu être enregistrés. Réessayez."
