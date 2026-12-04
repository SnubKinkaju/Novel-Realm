package com.novelrealm.mobile.ui.reader.appearance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.local.ReaderFont
import com.novelrealm.mobile.data.local.ReaderPreferences
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.settings.SegmentedChoice
import com.novelrealm.mobile.ui.settings.SegmentedChoices
import com.novelrealm.mobile.ui.settings.SettingsDivider
import com.novelrealm.mobile.ui.settings.SettingsScaffold
import com.novelrealm.mobile.ui.settings.SettingsSection
import com.novelrealm.mobile.ui.settings.SettingsLabel
import com.novelrealm.mobile.ui.settings.SettingsSwitchRow
import com.novelrealm.mobile.ui.settings.SettingsTopBar

private const val DISABLED_RESET_ALPHA = 0.4f

@Composable
fun ReaderSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderPreferencesViewModel = viewModel { ReaderPreferencesViewModel(ServiceLocator.preferencesStore) },
) {
    val preferences by viewModel.preferences.collectAsState()
    val prefs = preferences.reader
    var confirmReset by remember { mutableStateOf(false) }
    val isDefault = prefs == ReaderPreferences.DEFAULT

    SettingsScaffold(
        topBar = SettingsTopBar(
            title = "Lecture",
            onBack = onBack,
            actions = {
                IconButton(onClick = { confirmReset = true }, enabled = !isDefault) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Réinitialiser",
                        tint = if (isDefault) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_RESET_ALPHA)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            },
        ),
        modifier = modifier,
    ) {
        ReaderSettingsContent(prefs = prefs, onUpdate = viewModel::update, onRequestReset = { confirmReset = true })
    }

    if (confirmReset) {
        ResetDialog(
            onConfirm = {
                viewModel.reset()
                confirmReset = false
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun ReaderSettingsContent(
    prefs: ReaderPreferences,
    onUpdate: ReaderPreferencesUpdate,
    onRequestReset: () -> Unit,
) {
    val isDefault = prefs == ReaderPreferences.DEFAULT

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(16.dp))
        ReaderPreview(prefs)

        Spacer(Modifier.height(24.dp))
        SettingsSections(prefs = prefs, onUpdate = onUpdate)

        Spacer(Modifier.height(24.dp))
        ResetButton(isDefault = isDefault, onClick = onRequestReset)
        Spacer(Modifier.height(32.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun ColumnScope.SettingsSections(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    TextSettings(prefs = prefs, onUpdate = onUpdate)
    Spacer(Modifier.height(20.dp))
    AmbianceSettings(prefs = prefs, onUpdate = onUpdate)
    Spacer(Modifier.height(20.dp))
    ComfortSettings(prefs = prefs, onUpdate = onUpdate)
    Spacer(Modifier.height(20.dp))
    DiscussionSettings(prefs = prefs, onUpdate = onUpdate)
}

@Composable
private fun ResetButton(isDefault: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isDefault,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(50.dp),
    ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(if (isDefault) "Réglages par défaut" else "Réinitialiser les réglages")
    }
}

@Composable
private fun TextSettings(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    val margin = if (prefs.margin == 0) "Aucune" else "${prefs.margin} dp"

    SettingsSection(title = "Texte") {
        val slider: @Composable (SliderSetting) -> Unit = { setting ->
            PreferenceSlider(setting = setting, prefs = prefs, onUpdate = onUpdate, compact = false)
        }

        slider(SliderSetting("Taille du texte", "${prefs.fontSize} sp", ReaderSlider.FONT_SIZE))
        SettingsDivider()
        slider(SliderSetting("Interligne", oneDecimal(prefs.lineHeight), ReaderSlider.LINE_HEIGHT))
        SettingsDivider()
        slider(SliderSetting("Espace entre paragraphes", oneDecimal(prefs.paragraphGap), ReaderSlider.PARAGRAPH_GAP))
        SettingsDivider()
        slider(SliderSetting("Marges latérales", margin, ReaderSlider.MARGIN))
        SettingsDivider()
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Police", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            SegmentedChoice(
                choices = SegmentedChoices(ReaderFont.entries.toList(), prefs.font) { it.label },
                onSelect = { font -> onUpdate { it.copy(font = font) } },
            )
        }

        SettingsDivider()
        SettingsSwitchRow(
            label = SettingsLabel(
                icon = Icons.Filled.FormatAlignJustify,
                title = "Texte justifié",
                subtitle = "Aligne le texte sur les deux marges",
            ),
            checked = prefs.justify,
            onCheckedChange = { checked -> onUpdate { it.copy(justify = checked) } },
        )
    }
}

@Composable
private fun AmbianceSettings(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SettingsSection(title = "Ambiance") {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Fond de lecture", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Indépendant du thème de l'application",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            ThemeSwatches(
                selected = prefs.theme,
                size = SwatchSize.SCREEN,
                onSelect = { theme -> onUpdate { it.copy(theme = theme) } },
            )
        }
    }
}

@Composable
private fun ComfortSettings(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SettingsSection(title = "Confort") {
        SettingsSwitchRow(
            label = SettingsLabel(
                icon = Icons.Filled.Visibility,
                title = "Garder l'écran allumé",
                subtitle = "Évite la mise en veille pendant la lecture",
            ),
            checked = prefs.keepScreenOn,
            onCheckedChange = { checked -> onUpdate { it.copy(keepScreenOn = checked) } },
        )

        SettingsDivider()
        SettingsSwitchRow(
            label = SettingsLabel(
                icon = Icons.Filled.Fullscreen,
                title = "Plein écran",
                subtitle = "Masque les barres système pendant la lecture",
            ),
            checked = prefs.fullscreen,
            onCheckedChange = { checked -> onUpdate { it.copy(fullscreen = checked) } },
        )
    }
}

/** An account setting rather than a device one: switched off here, it is off on every screen of the account. */
@Composable
private fun DiscussionSettings(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate) {
    SettingsSection(title = "Discussions") {
        SettingsSwitchRow(
            label = SettingsLabel(
                icon = Icons.AutoMirrored.Filled.Comment,
                title = "Commentaires dans le texte",
                subtitle = "Marques en marge des paragraphes commentés. " +
                    "Les réactions et les citations restent.",
            ),
            checked = prefs.inTextComments,
            onCheckedChange = { checked -> onUpdate { it.copy(inTextComments = checked) } },
        )

        SettingsSwitchRow(
            label = SettingsLabel(
                icon = Icons.Outlined.EmojiEmotions,
                title = "Réactions sous les paragraphes",
                subtitle = "Petites puces emoji façon Discord, et le double tap " +
                    "pour réagir. Indépendant des commentaires.",
            ),
            checked = prefs.inTextReactions,
            onCheckedChange = { checked -> onUpdate { it.copy(inTextReactions = checked) } },
        )
    }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
        title = { Text("Réinitialiser ?") },
        text = {
            Text(
                "Les réglages de lecture reviendront à leurs valeurs d'origine. " +
                    "Le thème de l'application n'est pas touché.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Réinitialiser") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
