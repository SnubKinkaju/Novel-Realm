package com.novelrealm.mobile.core.designsystem.button

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FloatingButtonSpecTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theLabelFollowsScrollDirectionAndReturnsAtBothEnds() {
        compose.setContent {
            NovelRealmTheme {
                val list = rememberLazyListState()
                Scaffold(floatingActionButton = {
                    ScrollFloatingActionButton(resources.getString(R.string.common_resume), Icons.Rounded.PlayArrow, {}, list)
                }) { padding ->
                    LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("chapters"), state = list) {
                        items(60) { Text(it.toString(), Modifier.height(48.dp)) }
                    }
                }
            }
        }

        val button = compose.onNodeWithContentDescription(resources.getString(R.string.common_resume))
        button.assertIsDisplayed()

        val expanded = button.fetchSemanticsNode().boundsInRoot.width.toInt()
        val chapters = compose.onNodeWithTag("chapters")
        chapters.performScrollToIndex(35)
        compose.waitForIdle()
        assertTrue(button.fetchSemanticsNode().boundsInRoot.width.toInt() < expanded)
        chapters.performScrollToIndex(20)
        compose.waitForIdle()
        assertEquals(expanded, button.fetchSemanticsNode().boundsInRoot.width.toInt())
        chapters.performScrollToIndex(59)
        compose.waitForIdle()
        assertEquals(expanded, button.fetchSemanticsNode().boundsInRoot.width.toInt())
    }
}
