// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.preference

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha

data class PreferenceOptions(val subtitle: String? = null, val icon: ImageVector? = null, val enabled: Boolean = true,
    val widget: (@Composable () -> Unit)? = null)

@Composable
fun TextPreferenceWidget(title: String, modifier: Modifier = Modifier, options: PreferenceOptions = PreferenceOptions(),
    onPreferenceClick: (() -> Unit)? = null) {
    val (subtitle, icon, enabled, widget) = options
    val input = if (onPreferenceClick == null) Modifier else Modifier.clickable(enabled, onClick = onPreferenceClick)
    Row(modifier.then(input).fillMaxWidth().heightIn(min = 56.dp).alpha(if (enabled) 1f else ContentAlpha.DISABLED),
        verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, null, Modifier.padding(start = 16.dp, end = 8.dp), tint =
            MaterialTheme.colorScheme.primary) }
        Column(Modifier.weight(1f).padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 16.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, Modifier.alpha(ContentAlpha.SECONDARY), style = MaterialTheme.typography.bodySmall,
                    maxLines = 10)
            }
        }

        if (widget != null) Box(Modifier.padding(end = 16.dp)) { widget() }
    }
}

data class TogglePreference(val title: String, val checked: Boolean, val options: PreferenceOptions)
