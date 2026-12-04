package com.novelrealm.mobile.core.designsystem.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val TOP_BAR_HEIGHT = 56.dp

data class SettingsTopBar(
    val title: String,
    val onBack: () -> Unit,
    val actions: (@Composable () -> Unit)? = null,
)

/**
 * The title bar is built by hand rather than with Material 3's `TopAppBar`, still experimental: its signature moves
 * between versions, and the gap between the Compose BOM and the `lifecycle`/`activity` libraries makes such an API
 * crash with a `NoSuchMethodError`. A `Surface` and a `Row` are stable and render the same.
 */
@Composable
fun SettingsScaffold(
    topBar: SettingsTopBar,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SettingsTitleBar(topBar)
        content()
    }
}

@Composable
private fun SettingsTitleBar(topBar: SettingsTopBar) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .height(TOP_BAR_HEIGHT)
                .fillMaxWidth(),
        ) {
            IconButton(onClick = topBar.onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
            }

            Text(
                text = topBar.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            topBar.actions?.let { actions ->
                actions()
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}
