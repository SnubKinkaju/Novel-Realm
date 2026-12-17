package com.novelrealm.mobile.core.designsystem.button

import androidx.compose.ui.graphics.vector.ImageVector

enum class NrButtonKind { Primary, Secondary, Tonal, Text, Destructive, DestructiveText }

enum class NrButtonStatus { Ready, Disabled, Loading }

data class NrButtonSpec(
    val label: String,
    val kind: NrButtonKind = NrButtonKind.Primary,
    val state: NrButtonStatus = NrButtonStatus.Ready,
    val icon: ImageVector? = null,
)

enum class NrIconKind { Standard, Tonal, Danger }

data class NrIconButtonSpec(
    val description: String,
    val icon: ImageVector,
    val kind: NrIconKind = NrIconKind.Standard,
    val state: NrButtonStatus = NrButtonStatus.Ready,
    val checked: Boolean? = null,
    val highlighted: Boolean = false,
)
