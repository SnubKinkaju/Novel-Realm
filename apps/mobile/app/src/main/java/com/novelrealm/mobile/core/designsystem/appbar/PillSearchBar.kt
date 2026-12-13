package com.novelrealm.mobile.core.designsystem.appbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.field.NrPillSearchField
import com.novelrealm.mobile.core.designsystem.field.NrPillSearchSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * A bar that is a search, as Instagram opens one: the way back, then the kit's pill field, which takes the focus while
 * it is empty, and a cross once something is typed.
 */
@Composable
fun PillSearchBar(query: String, onChange: (String) -> Unit, options: PillSearchOptions,
    modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).heightIn(min = NrSize.bar)
        .padding(start = NrSpace.xs, end = NrSpace.md), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs),
        verticalAlignment = Alignment.CenterVertically) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.common_back), Icons.AutoMirrored.Outlined.ArrowBack),
            options.onBack)
        NrPillSearchField(query, onChange,
            NrPillSearchSpec(options.placeholder, onSearch = options.onSearch, focusWhenEmpty = true),
            Modifier.weight(1f))
    }
}

/** What a pill search bar says and does: its [placeholder], the way back, and what the keyboard's search key does. */
data class PillSearchOptions(val placeholder: String, val onBack: () -> Unit, val onSearch: (String) -> Unit = {})
