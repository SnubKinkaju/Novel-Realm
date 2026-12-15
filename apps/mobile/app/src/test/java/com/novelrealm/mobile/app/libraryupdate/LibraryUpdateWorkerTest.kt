package com.novelrealm.mobile.app.libraryupdate

import com.novelrealm.mobile.core.data.library.refresh.UpdateError
import com.novelrealm.mobile.core.data.library.refresh.UpdateFailure
import com.novelrealm.mobile.core.data.library.refresh.UpdatedNovel
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryUpdateWorkerTest {

    private val foundHere = UpdatedNovel(1, "Aube", emptyList(), foundHere = true)
    private val fromServer = UpdatedNovel(2, "Brume", emptyList(), foundHere = false)

    @Test
    fun anAutomaticUpdateLeavesToThePushTheChaptersOtherMembersFound() {
        assertEquals(listOf(foundHere), toldOf(listOf(foundHere, fromServer), automatic = true))
        assertEquals(listOf(foundHere, fromServer), toldOf(listOf(foundHere, fromServer), automatic = false))
    }

    @Test
    fun theFileOfTheFailuresGroupsTheNovelsByErrorThenBySource() {
        val failures = listOf(
            UpdateFailure(1, "Aube", "lumiere", UpdateError.NoChapters),
            UpdateFailure(2, "Brume", "lumiere", UpdateError.Site(IOException("down"))),
            UpdateFailure(3, "Cendre", "chikari", UpdateError.NoChapters),
        )

        val text = errorFileText("Errors", failures) { error ->
            if (error == UpdateError.NoChapters) "No chapters found" else "The site failed"
        }

        assertEquals("""
            Errors


            ! No chapters found
              # lumiere
                - Aube
              # chikari
                - Cendre

            ! The site failed
              # lumiere
                - Brume

        """.trimIndent(), text)
    }
}
