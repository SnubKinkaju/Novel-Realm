package com.novelrealm.mobile.app.catalogcontrols

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionOverflow
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCommand
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeRow
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionPlacement
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

private const val FIRST_CHAPTER = 7

private val titles = listOf("Le sel sur la pierre", "La vigie", "Une lettre à la mer")

private data class ChapterListExample(val chosen: List<Int>, val read: List<Int>, val saved: List<Int>)
private data class ChapterExampleEvents(val update: (List<Int>, Boolean) -> Unit,
    val select: (List<Int>) -> Unit, val open: (Int) -> Unit)

internal val GestureFamily = CatalogFamily("Chapitres", "gestures", page = { this.ChapterExample(it) })

@Composable
private fun NrAppearance.ChapterExample(close: () -> Unit) {
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val current = opened

    if (current == null) {
        this@ChapterExample.ChapterList(close) { opened = it }
    } else {
        val back = { opened = null }
        BackHandler(onBack = back)
        NrScreen(NrFrame.Detail(NrTopBarSpec(titles[current], back))) { padding ->
            NrText(NrTextRole.Body, "La mer s’était retirée pendant la nuit.", Modifier.padding(padding)
                .padding(NrSpace.lg))
        }
    }
}

@Composable
private fun NrAppearance.ChapterList(close: () -> Unit, open: (Int) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val read = rememberSaveable { mutableStateOf(listOf(0)) }
    val saved = rememberSaveable { mutableStateOf(listOf(1)) }
    val update: (List<Int>, Boolean) -> Unit = { ids, bookmark ->
        val target = if (bookmark) saved else read
        target.value = changedIndices(target.value, ids)
        chosen = emptyList()
    }

    val state = ChapterListExample(chosen, read.value, saved.value)
    val events = ChapterExampleEvents(update, { chosen = it }, open)
    this.ChapterListFrame(state, events, close)
}

private fun changedIndices(before: List<Int>, ids: List<Int>): List<Int> =
    if (before.containsAll(ids)) before - ids.toSet() else (before + ids).distinct()

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NrAppearance.ChapterListFrame(state: ChapterListExample, events: ChapterExampleEvents, close: () -> Unit) {
    val appearance = this

    val selecting = state.chosen.isNotEmpty()
    val back = if (selecting) ({ events.select(emptyList()) }) else close
    BackHandler(onBack = back)

    val top = if (selecting) null else NrTopBarSpec("Chapitres", back)
    val bottom: (@Composable () -> Unit)? = if (selecting) ({
        SelectionActionBar(true, commands(state, events), placement = SelectionPlacement.Embedded)
    })
        else null
    NrScreen(NrFrame.Detail(top, bottom)) { padding ->
        Column(Modifier.padding(padding)) {
            if (selecting) SelectionAppBar(SelectionBarOptions(state.chosen.size, back, WindowInsets(0))) {
                SelectionOverflow(listOf(NrMenuItemSpec("Tout sélectionner", {
                    events.select(titles.indices.toList())
                })), owner = appearance)
            }

            titles.forEachIndexed { index, title -> appearance.ChapterExampleRow(index, title, state, events) }
        }
    }
}

private fun commands(state: ChapterListExample, events: ChapterExampleEvents): List<SelectionCommand> {
    val (chosen, read, saved) = state
    val readLabel = if (chosen.all { it in read }) "Marquer non lu" else "Marquer lu"
    val saveLabel = bookmarkLabel(chosen.all { it in saved })

    return listOf(SelectionCommand(readLabel, Icons.Outlined.Check, { events.update(chosen, false) }),
        SelectionCommand(saveLabel, Icons.Outlined.Bookmark, { events.update(chosen, true) }))
}

@Composable
private fun NrAppearance.ChapterExampleRow(index: Int, title: String, state: ChapterListExample,
    events: ChapterExampleEvents) {
    val appearance = this

    val active = index in state.chosen
    val selecting = state.chosen.isNotEmpty()
    val read = index in state.read
    val saved = index in state.saved
    val toggle = { events.select(changedIndices(state.chosen, listOf(index))) }
    val open = if (selecting) toggle else ({ events.open(index) })
    val mark = readCommand(read) { events.update(listOf(index), false) }
    val bookmark = NrSwipeCommand(bookmarkLabel(saved), Icons.Outlined.Bookmark) {
        events.update(listOf(index), true)
    }

    val row = NrRowSpec("${index + FIRST_CHAPTER}. $title", onClick = open, onLongClick = toggle, subdued = read,
        clickLabel = if (selecting) "Modifier la sélection" else "Ouvrir")
    val readingState = if (read) "Lu" else "Non lu"
    val background = if (active) Modifier.background(appearance.colors.accentSoft) else Modifier
    val marker = chapterMarker(active, saved)
    appearance.NrSwipeRow(NrSwipeSpec(index, mark, bookmark, enabled = !selecting)) {
        appearance.NrListRow(row, background.semantics {
            if (selecting) selected = active
            stateDescription = readingState
        }, trailing = { marker?.let { NrIcon(it) } })
    }
}

private fun bookmarkLabel(saved: Boolean) = if (saved) "Retirer le signet" else "Ajouter un signet"

private fun readCommand(read: Boolean, apply: () -> Unit): NrSwipeCommand =
    if (read) NrSwipeCommand("Marquer non lu", Icons.Outlined.RemoveDone, apply)
    else NrSwipeCommand("Marquer lu", Icons.Outlined.Check, apply)

private fun chapterMarker(selected: Boolean, saved: Boolean): NrIconSpec? = when {
    selected -> NrIconSpec(Icons.Outlined.Check, null)
    saved -> NrIconSpec(Icons.Outlined.Bookmark, "Signet")
    else -> null
}
