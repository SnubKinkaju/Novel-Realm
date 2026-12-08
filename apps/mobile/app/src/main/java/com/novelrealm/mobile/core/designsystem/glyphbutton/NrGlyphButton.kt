package com.novelrealm.mobile.core.designsystem.glyphbutton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
fun NrGlyphButton(spec: NrGlyphSpec, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = materialAppearance().colors

    Box(modifier.size(NrSize.touch).clip(NrShape.circle).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = spec.description }, contentAlignment = Alignment.Center) {
        Text(spec.glyph, style = spec.style.copy(color = colors.ink))
    }
}

/** A button that shows a few letters in their own [style] instead of an icon, such as "Aa" in a typeface. */
data class NrGlyphSpec(val glyph: String, val description: String, val style: TextStyle)
