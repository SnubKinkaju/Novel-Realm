package com.novelrealm.mobile.core.designsystem.icon

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor

@Composable
fun NrIcon(spec: NrIconSpec, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(spec.image, contentDescription = spec.description, modifier = modifier.size(spec.size), tint = tint)
}
