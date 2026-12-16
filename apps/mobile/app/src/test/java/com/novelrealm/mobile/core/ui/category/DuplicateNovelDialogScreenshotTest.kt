package com.novelrealm.mobile.core.ui.category

import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The novels of the library of the same title, one of them from a source whose extension is gone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class DuplicateNovelDialogScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun eachDuplicateShowsItsDetailsAndItsSource() {
        val duplicates = listOf(
            DuplicateNovelCard(1, "La Mer des brumes", null, "Lina Ferrand", null, status = 1, chapterCount = 142,
                source = DuplicateSource("Brumes et Lanternes", installed = true)),
            DuplicateNovelCard(2, "La Mer des brumes", null, "Lina Ferrand", "Théo Marin", status = 6,
                chapterCount = 1, source = DuplicateSource("Lumière Nocturne", installed = false)),
        )

        val actions = DuplicateNovelActions(onDismissRequest = {}, onConfirm = {}, onOpenNovel = {}, onMigrate = {})

        screenshots.captureDialog("novel-duplicates") { DuplicateNovelDialog(duplicates, actions) }
    }
}
