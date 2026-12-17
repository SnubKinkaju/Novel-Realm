package com.novelrealm.mobile.feature.updates.rows

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.libraryupdate.run.ManualUpdate
import com.novelrealm.mobile.core.data.libraryupdate.run.ManualUpdateSummary
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class UpdatesLastUpdatedHeaderTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aReportOnlyOpensOnRequestAndDisappearsWhenTheProfileCloses() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = mutableStateOf<ManualUpdate?>(ManualUpdate(2, 36, 2, summary = ManualUpdateSummary(5, 31, 0)))
        val details = context.getString(R.string.library_update_summary, 5, 31, 2, 0)
        val header = context.getString(R.string.updates_last_updated_message,
            context.getString(R.string.updates_last_updated_never))

        compose.setContent { NovelRealmTheme { UpdatesLastUpdatedHeader(0L, report = report.value) } }

        compose.onNodeWithText(details).assertDoesNotExist()
        compose.onNodeWithText(header).performClick()
        compose.onNodeWithText(details).assertExists()
        compose.onNodeWithText(context.getString(R.string.library_report_category)).assertExists()
        compose.onNodeWithText(header).performClick()
        compose.onNodeWithText(details).assertDoesNotExist()
        compose.onNodeWithText(header).performClick()

        compose.runOnIdle { report.value = null }

        compose.onNodeWithText(details).assertDoesNotExist()
        compose.onNodeWithText(header).assertHasNoClickAction()
    }
}
