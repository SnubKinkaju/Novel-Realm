package com.novelrealm.mobile.app.catalog

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

internal data class CatalogFamily(val title: String, val route: String = title,
    val page: (@Composable NrAppearance.(onBack: () -> Unit) -> Unit)? = null,
        val example: @Composable NrAppearance.() -> Unit = {})
