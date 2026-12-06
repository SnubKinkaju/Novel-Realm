package com.novelrealm.mobile.app.catalogtokens

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val GeometryFamily = CatalogFamily("Espaces et formes") {
    val colors = MaterialTheme.colorScheme
    val spaces = with(NrSpace) { listOf(hair, xs, sm, md, lg, xl, xxl, section, hero) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        NrText(NrTextRole.Section, "Échelle d’espacement")
        spaces.forEach { size ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
                Box(Modifier.size(size, NrSpace.sm).background(colors.primary, NrShape.pill))
                NrText(NrTextRole.Meta, "${size.value.toInt()} dp")
            }
        }

        NrText(NrTextRole.Section, "Rayons")
        Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            listOf(NrShape.tiny, NrShape.small, NrShape.medium, NrShape.large, NrShape.pill).forEach { shape ->
                Box(Modifier.size(NrSpace.section).background(colors.onSurfaceVariant, shape))
            }
        }
    }
}
