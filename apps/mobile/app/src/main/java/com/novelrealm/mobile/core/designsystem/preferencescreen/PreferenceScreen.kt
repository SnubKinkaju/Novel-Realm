// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.preferencescreen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.preference.PreferenceGroupHeader
import com.novelrealm.mobile.core.designsystem.spacing.padding
import kotlinx.coroutines.delay

private const val SCROLL_DELAY_MILLIS = 500L
private const val KEY_SEPARATOR = '\u001F'

/** The setting a search opened the screen on, by its [preferenceKey]; [onShown] runs once it is in view. */
data class PreferenceHighlightTarget(val key: String? = null, val onShown: () -> Unit = {})

/**
 * What names a setting for the search and the highlight: a row of a group carries the group's title, so a row and a
 * header sharing a title, as « Messages privés » in Notifications, are told apart.
 */
fun preferenceKey(group: String?, title: String): String = if (group == null) title else "$group$KEY_SEPARATOR$title"

/** Mihon's settings list: groups under their header, a gap between groups, and the searched setting brought in view. */
@Composable
fun PreferenceScreen(items: List<Preference>, modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(), target: PreferenceHighlightTarget = PreferenceHighlightTarget()) {
    val state = rememberLazyListState()
    val key = target.key
    val index = key?.let(items::highlightIndex) ?: -1
    LaunchedEffect(key, index) {
        if (index >= 0) {
            delay(SCROLL_DELAY_MILLIS)
            state.animateScrollToItem(index)
            target.onShown()
        }
    }

    LazyColumn(modifier, state, contentPadding) {
        items.forEachIndexed { position, preference ->
            when (preference) {
                is Preference.Group -> if (preference.visible) group(preference, key, position < items.lastIndex)
                is Preference.Item -> item { PreferenceRow(preference, preference.title == key) }
            }
        }
    }
}

private fun LazyListScope.group(group: Preference.Group, key: String?, gap: Boolean) {
    item { PreferenceHighlight(group.title == key) { PreferenceGroupHeader(group.title) } }
    items(group.items) { PreferenceRow(it, preferenceKey(group.title, it.title) == key) }
    item { if (gap) Spacer(Modifier.height(MaterialTheme.padding.small + MaterialTheme.padding.extraSmall)) }
}

/** The position in the list of the setting named [key], counted as [PreferenceScreen] lays the rows out. */
internal fun List<Preference>.highlightIndex(key: String): Int = flatMap { preference ->
    when (preference) {
        is Preference.Group -> if (!preference.visible) emptyList() else
            listOf(preference.title) + preference.items.map { preferenceKey(preference.title, it.title) } + listOf(null)
        is Preference.Item -> listOf(preference.title)
    }
}.indexOf(key)
