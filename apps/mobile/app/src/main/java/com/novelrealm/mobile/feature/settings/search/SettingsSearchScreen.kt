// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.search

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.keyboard.FocusWhenResumed
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page
import com.novelrealm.mobile.feature.settings.hub.settingsEntry
import kotlinx.coroutines.flow.collectLatest

/**
 * Mihon's search of the settings: a field in the bar, and the settings of every screen that hold the words typed, each
 * under its breadcrumbs. [preferences] lists a category as its screen draws it, so a setting hidden there is not found.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSearchScreen(navigation: SettingsSearchNavigation, modifier: Modifier = Modifier,
    preferences: @Composable (Page) -> List<Preference>) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val list = rememberLazyListState()
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    SideEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }

    Scaffold(modifier, bars = ScaffoldBars(topBar = {
        SearchBar(query, { value -> query = value }, navigation.onBack, focus::clearFocus)
    })) { inset ->
        val sections = listOf(
            searchSection(Page.Appearance, preferences), searchSection(Page.Library, preferences),
            searchSection(Page.Reader, preferences), searchSection(Page.Downloads, preferences),
            searchSection(Page.Account, preferences), searchSection(Page.Notifications, preferences),
            searchSection(Page.Storage, preferences), searchSection(Page.Privacy, preferences),
            searchSection(Page.Advanced, preferences), searchSection(Page.About, preferences),
        )

        val index = settingsIndex(sections)
        val results by produceState<List<SettingsSearchResult>?>(null, index) {
            snapshotFlow { query }.collectLatest { value = if (it.isBlank()) null else index.search(it) }
        }

        Crossfade(results, label = "results") { found ->
            when {
                found == null -> Unit
                found.isEmpty() -> EmptyScreen(
                    stringResource(com.novelrealm.mobile.R.string.settings_search_no_results))
                else -> SettingsSearchResults(found, list, inset) { navigation.onOpen(it.page, it.key) }
            }
        }
    }
}

@Composable
private fun searchSection(page: Page, preferences: @Composable (Page) -> List<Preference>): SettingsSection {
    val entry = settingsEntry(page)

    return SettingsSection(page, stringResource(entry.label), preferences(page))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onBack: () -> Unit, onDone: () -> Unit) {
    Column {
        AppBar(titleContent = { SearchField(query, onQuery, onDone) }, options = AppBarOptions(
            navigateUp = onBack, actions = {
                if (query.isNotEmpty()) {
                    NrIconButton(NrIconButtonSpec(
                        stringResource(com.novelrealm.mobile.R.string.settings_search_clear_label),
                        Icons.Rounded.Close), { onQuery("") })
                }
            }))
        HorizontalDivider()
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onDone: () -> Unit) {
    val focusRequester = remember { FocusRequester() }

    FocusWhenResumed(focusRequester)

    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(query, onQuery, Modifier.fillMaxWidth().focusRequester(focusRequester),
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface), singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), decorationBox = { field ->
            if (query.isEmpty()) {
                Text(stringResource(com.novelrealm.mobile.R.string.settings_search_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = style)
            }

            field()
        })
}
