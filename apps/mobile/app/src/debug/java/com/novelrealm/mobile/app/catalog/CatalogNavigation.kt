package com.novelrealm.mobile.app.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

@Composable
internal fun NrAppearance.CatalogNavigation(families: Boolean, onSelect: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        listOf("Aperçu", "Familles").forEachIndexed { index, label ->
            val selected = (index == 1) == families
            NrButton(NrButtonSpec(label, if (selected) NrButtonKind.Tonal else NrButtonKind.Text),
                { onSelect(index == 1) }, Modifier.semantics { this.selected = selected }, owner =
                    this@CatalogNavigation)
        }
    }
}

@Composable
internal fun CatalogLink(title: String, onOpen: () -> Unit) {
    NrSurface(NrSurfaceSpec(outlined = true)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(NrSpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NrText(NrTextRole.Item, title, Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
        }
    }
}
