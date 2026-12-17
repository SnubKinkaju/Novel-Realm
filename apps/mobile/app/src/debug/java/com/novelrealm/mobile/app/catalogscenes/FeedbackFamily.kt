package com.novelrealm.mobile.app.catalogscenes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrRefresh
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.notice.NrToast
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

private const val EXAMPLES_TITLE = "Messages et actions"

private enum class HistoryPhase(val label: String) {
    Content("Prête"), Loading("Chargement"), Empty("Vide"), Error("Erreur"), Offline("Hors ligne"),
    OfflineWithHistory("Hors ligne avec données"), Refreshing("Actualisation"),
}

internal val FeedbackFamily = CatalogFamily("États et annulation", "feedback", page = { this.HistoryFeedback(it) })

@Composable
private fun NrAppearance.HistoryFeedback(close: () -> Unit) {
    val appearance = this

    var selected by rememberSaveable { mutableStateOf(HistoryPhase.Content) }
    var sequence by rememberSaveable { mutableIntStateOf(0) }
    var visible by rememberSaveable { mutableStateOf(books.indices.toList()) }
    var pending by rememberSaveable { mutableStateOf(emptyMap<Int, Int>()) }
    var examples by rememberSaveable { mutableStateOf(false) }

    if (examples) {
        appearance.NoticeExamples { examples = false }

        return
    }

    val queue = NrNoticeQueue(pending.map { (id, index) ->
        NrNotice(id.toString(), "Lecture retirée · ${books[index].title}", "Annuler")
    }) { id, result ->
        val index = pending[id.toInt()]

        if (index != null && result == NrNoticeResult.Performed) visible = (visible + index).sorted()
        pending = pending - id.toInt()
    }

    val top = NrTopBarSpec("Historique", close, actions = {
        appearance.PhaseMenu(selected, { examples = true }) { selected = it }
    })
    val bottom: (@Composable () -> Unit)? = if (selected == HistoryPhase.Content && visible.isNotEmpty()) ({
        NrButton(NrButtonSpec("Retirer la dernière lecture"), {
            visible.lastOrNull()?.let { index ->
                sequence++
                pending = pending + (sequence to index)
                visible = visible - index
            }
        }, Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg).padding(bottom = NrSpace.sm), owner = appearance)
    }) else null

    val feedback = NrScreenFeedback(historyPhase(selected, visible.isEmpty()) { selected = HistoryPhase.Content },
        NrRefresh(selected == HistoryPhase.Refreshing) { selected = HistoryPhase.Refreshing }, notices = queue,
        appearance = appearance)
    NrScreen(NrFrame.Detail(top, bottom), feedback) { padding ->
        LazyColumn(Modifier.padding(padding)) { item { HistoryScene(visible, owner = appearance) } }
    }
}

private fun historyPhase(selected: HistoryPhase, empty: Boolean, retry: () -> Unit): NrPhase {
    val offline = NrMessage("Hors connexion", "Reconnectez-vous pour charger l’historique.",
        NrMessageActionSpec("Réessayer", retry))
    val emptyPhase = NrPhase.Empty(NrMessage("Aucune lecture", ""))

    return when (selected) {
        HistoryPhase.Loading -> NrPhase.Loading(NrSkeletonPattern.Row)
        HistoryPhase.Empty -> emptyPhase
        HistoryPhase.Error -> NrPhase.Error(NrMessage("Chargement impossible", "", offline.action))
        HistoryPhase.Offline -> NrPhase.Offline(offline, false)
        HistoryPhase.OfflineWithHistory -> NrPhase.Offline(offline, true)
        HistoryPhase.Content, HistoryPhase.Refreshing -> if (empty) emptyPhase else NrPhase.Content
    }
}

@Composable
private fun NrAppearance.PhaseMenu(selected: HistoryPhase, onExamples: () -> Unit,
    onSelect: (HistoryPhase) -> Unit) {
    val appearance = this

    var open by rememberSaveable { mutableStateOf(false) }
    val options = listOf(NrMenuItemSpec(EXAMPLES_TITLE, onExamples)) + HistoryPhase.entries.map { state ->
        NrMenuItemSpec(state.label, { onSelect(state) }, checked = selected == state)
    }

    appearance.NrMenu(NrMenuSpec(open, options, "État de la liste"), { open = false }) {
        NrIconButton(NrIconButtonSpec("État de la liste", Icons.Outlined.Tune), { open = true }, owner = appearance)
    }
}

private enum class MessageExample(val title: String, val detail: String) {
    Brief("Message bref", "Fin de la lecture"),
    Close("Message avec fermeture", "Enregistrement de la couverture"),
    Retry("Réessayer après une erreur", "Chargement de la page suivante"),
    Add("Invitation à ajouter", "Ajout à la bibliothèque"),
    Toast("Toast Android", "Effacement des cookies dans les réglages"),
    ;

    fun notice(id: String): NrNotice = when (this) {
        Brief -> NrNotice(id, UiText.Resource(R.string.history_no_next_chapter_message))
        Close -> NrNotice(id, UiText.Resource(R.string.novel_cover_saved_message), withDismissAction = true)
        Retry -> NrNotice(id, UiText.Resource(R.string.error_site_connection_message),
            UiText.Resource(R.string.common_retry), indefinite = true)
        Add -> NrNotice(id, UiText.Resource(R.string.novel_add_to_library_message),
            UiText.Resource(R.string.novel_add_to_library_label), withDismissAction = true, indefinite = true)
        Toast -> NrNotice(id, UiText.Resource(R.string.settings_cookies_cleared_message))
    }
}

@Composable
private fun NrAppearance.NoticeExamples(onBack: () -> Unit) {
    val appearance = this

    BackHandler(onBack = onBack)

    var sequence by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<MessageExample?>(null) }
    val notice = selected?.notice(sequence.toString())
    val toast = selected == MessageExample.Toast
    val notices = NrNoticeQueue(listOfNotNull(notice.takeUnless { toast })) { id, _ ->
        if (sequence.toString() == id) selected = null
    }

    if (toast) NrToast(listOfNotNull(notice)) { selected = null }

    val frame = NrFrame.Detail(NrTopBarSpec(EXAMPLES_TITLE, onBack))
    NrScreen(frame, NrScreenFeedback(notices = notices, appearance = appearance)) { padding ->
        LazyColumn(contentPadding = padding) {
            items(MessageExample.entries.size) { index ->
                val sample = MessageExample.entries[index]
                appearance.NrListRow(NrRowSpec(sample.title, sample.detail, onClick = {
                    sequence++
                    selected = sample
                }))
            }
        }
    }
}
