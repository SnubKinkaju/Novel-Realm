package com.novelrealm.mobile.core.ui.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabSelectionEffectTest {
    @get:Rule
    val compose = createComposeRule()

    private val selecting = MutableStateFlow(false)
    private val reported = mutableListOf<Boolean>()
    private var ended = 0

    @Test
    fun aSelectionStartedAndEndedAfterTheFirstCompositionReachesTheShell() {
        show(current = { true })

        selecting.value = true
        compose.waitForIdle()
        selecting.value = false
        compose.waitForIdle()

        compose.runOnIdle { assertEquals(listOf(false, true, false), reported.distinctNeighbours()) }
    }

    @Test
    fun leavingTheTabEndsItsSelectionAndBringsTheBarBack() {
        val shown = show(current = { false })

        selecting.value = true
        compose.waitForIdle()
        shown.value = false

        compose.runOnIdle {
            assertEquals(1, ended)
            assertEquals(false, reported.last())
        }
    }

    @Test
    fun aScreenPushedInsideTheTabKeepsItsSelection() {
        val shown = show(current = { true })

        selecting.value = true
        compose.waitForIdle()
        shown.value = false

        compose.runOnIdle {
            assertEquals(0, ended)
            assertEquals(false, reported.last())
        }
    }

    private fun show(current: () -> Boolean): MutableState<Boolean> {
        val shown = mutableStateOf(true)
        val link = TabSelection(reported::add, current)

        compose.setContent {
            if (shown.value) SelectingTab(selecting, link) { ended++ }
        }

        return shown
    }
}

/** A tab as the library is: it collects its state by delegation and reads the selection only through the lambda. */
@Composable
private fun SelectingTab(source: StateFlow<Boolean>, link: TabSelection, onEnd: () -> Unit) {
    val selecting by source.collectAsState()

    TabSelectionEffect(link, { selecting }, onEnd)
}

private fun List<Boolean>.distinctNeighbours(): List<Boolean> = filterIndexed { index, value ->
    index == 0 || this[index - 1] != value
}
