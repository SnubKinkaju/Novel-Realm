// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.mobile.core.designsystem.preference.CheckboxPreferenceWidget
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.navigation.MoveWhenResumed

@Composable
internal fun SharedShelvesScreen(route: SharedShelvesRoute, navigation: SharedShelvesNavigation,
    modifier: Modifier = Modifier, viewModel: PrivacyViewModel = viewModel(factory = PrivacyViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf<LongArray?>(null) }
    val reload = { viewModel.onAction(PrivacyAction.Load(shelves = true)) }
    ReloadEffect(onStart = reload)
    MoveWhenResumed(state.savedShelves) { navigation.onBack() }

    val shelves = state.shelves.orEmpty()
    val original = state.preferences?.sharedShelfIds.orEmpty()
    val selected = (draft?.toSet() ?: original.toSet()).intersect(shelves.map { it.id }.toSet())
    val ready = state.canEditShelves
    val canApply = ready && (route.enableSharing || selected != original.toSet())
    val apply = {
        viewModel.onAction(PrivacyAction.Change(SocialPreferencesRequest(
            shareLibrary = true.takeIf { route.enableSharing }, sharedShelfIds = selected.sorted())))
    }

    Surface(modifier, shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor) {
        Column(Modifier.padding(24.dp)) {
            Text(stringResource(R.string.settings_shared_shelves_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            ShelfChoices(shelves, selected, ready) { id ->
                draft = selected.toggleShelf(id)
            }

            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (state.error != null) TextButton(onClick = reload) { Text(stringResource(R.string.common_retry)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = navigation.onBack) { Text(stringResource(R.string.common_cancel)) }
                TextButton(enabled = canApply, onClick = apply) { Text(stringResource(R.string.common_apply)) }
            }
        }
    }
}


@Composable
private fun ColumnScope.ShelfChoices(shelves: List<ShelfRowResponse>, selected: Set<Long>,
    enabled: Boolean, toggle: (Long) -> Unit) {
    LazyColumn(Modifier.weight(1f, fill = false)) {
        items(shelves, key = { it.id }) { shelf ->
            CheckboxPreferenceWidget(shelf.name, shelf.id in selected, { toggle(shelf.id) }, enabled = enabled)
        }
    }
}


private val PrivacyUiState.canEditShelves: Boolean
    get() = shelves != null && preferences != null && !busy

private fun Set<Long>.toggleShelf(id: Long): LongArray =
    (if (id in this) this - id else this + id).toLongArray()
