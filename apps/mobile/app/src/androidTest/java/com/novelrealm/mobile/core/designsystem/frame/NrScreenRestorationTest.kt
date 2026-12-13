package com.novelrealm.mobile.core.designsystem.frame

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NrScreenRestorationTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun returningToAListRestoresItsPositionAndItsLastItemClearsTheDock() {
        val key = mutableStateOf("all")
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NovelRealmTheme {
                NrScreen(NrFrame.Detail(bottomBar = {
                    NrButton(NrButtonSpec(resources.getString(R.string.common_resume)), {}, Modifier.testTag("dock"))
                }, listRestorationKey = key.value)) { insets ->
                    LazyColumn(Modifier.fillMaxSize().testTag("list"), rememberLazyListState(),
                        contentPadding = insets) {
                        items(80) { NrText(NrTextRole.Item, "${key.value}/$it", Modifier.height(64.dp)) }
                    }
                }
            }
        }

        compose.onNodeWithTag("list").performScrollToIndex(60)
        compose.runOnIdle { key.value = "saved" }
        compose.onNodeWithText("saved/0").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { key.value = "all" }
        compose.onNodeWithText("all/60").assertIsDisplayed()
        compose.onNodeWithTag("list").performScrollToIndex(79)

        val last = compose.onNodeWithText("all/79").fetchSemanticsNode().boundsInRoot
        val dock = compose.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot

        assertTrue(last.bottom <= dock.top + 1f)
    }
}
