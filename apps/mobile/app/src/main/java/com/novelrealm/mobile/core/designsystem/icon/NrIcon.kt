package com.novelrealm.mobile.core.designsystem.icon

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun NrIcon(spec: NrIconSpec, modifier: Modifier = Modifier) {
    Icon(spec.image, contentDescription = spec.description, modifier = modifier.size(spec.size))
}
