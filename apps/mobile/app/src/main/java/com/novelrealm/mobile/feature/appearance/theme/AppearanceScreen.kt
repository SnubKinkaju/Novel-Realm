package com.novelrealm.mobile.ui.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.local.AccentId
import com.novelrealm.mobile.data.local.ThemeMode
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.settings.SettingsScaffold
import com.novelrealm.mobile.ui.settings.SettingsTopBar

private const val ACCENTS_PER_ROW = 3
private val THEME_MODE_ORDER = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)
private const val ACCOUNT_SYNC_NOTICE =
    "Tes réglages sont enregistrés sur ton compte : tu les retrouves sur le site web et sur tes autres appareils."

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = viewModel { AppearanceViewModel(ServiceLocator.preferencesStore) },
) {
    val preferences by viewModel.preferences.collectAsState()

    SettingsScaffold(topBar = SettingsTopBar(title = "Apparence", onBack = onBack), modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            ThemePreviewCard()

            Spacer(Modifier.height(28.dp))
            SectionLabel("Thème")
            ThemeModeRow(selected = preferences.themeMode, onSelect = viewModel::selectThemeMode)

            Spacer(Modifier.height(28.dp))
            SectionLabel("Couleur d'accent")
            AccentGrid(selected = preferences.accent, onSelect = viewModel::selectAccent)

            Spacer(Modifier.height(12.dp))
            Text(
                text = ACCOUNT_SYNC_NOTICE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, bottom = 12.dp),
    )
}

@Composable
private fun ThemeModeRow(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        THEME_MODE_ORDER.forEach { mode ->
            ThemeModeCard(
                mode = mode,
                selected = selected == mode,
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AccentGrid(selected: AccentId, onSelect: (AccentId) -> Unit) {
    AccentId.entries.chunked(ACCENTS_PER_ROW).forEach { rowAccents ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            rowAccents.forEach { accent ->
                AccentSwatch(
                    accent = accent,
                    selected = selected == accent,
                    onClick = { onSelect(accent) },
                    modifier = Modifier.weight(1f),
                )
            }

            repeat(ACCENTS_PER_ROW - rowAccents.size) { Spacer(Modifier.weight(1f)) }
        }

        Spacer(Modifier.height(12.dp))
    }
}
