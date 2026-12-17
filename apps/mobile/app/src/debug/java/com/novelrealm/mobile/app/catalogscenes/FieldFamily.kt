package com.novelrealm.mobile.app.catalogscenes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.designsystem.choice.NrSwitchRow
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrInlineField
import com.novelrealm.mobile.core.designsystem.field.NrInlineFieldSpec
import com.novelrealm.mobile.core.designsystem.field.NrInlineKind
import com.novelrealm.mobile.core.designsystem.field.NrSearchEvents
import com.novelrealm.mobile.core.designsystem.field.NrSearchField
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val FieldFamily = CatalogFamily("Champs", "fields") {
    val appearance = this

    var email by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("alix@")) }
    var secret by remember { mutableStateOf(TextFieldValue()) }
    var message by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val focus = LocalFocusManager.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        appearance.NrSearchField(query, NrSearchEvents("Rechercher un roman ou un lecteur", { query = it }))
        NrText(NrTextRole.Section, "Se connecter")

        val invalid = email.text.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email.text).matches()
        NrTextField(NrFieldModel(email, "Adresse e-mail", NrFieldKind.Email, imeAction = ImeAction.Next,
            error = if (invalid) "Saisissez une adresse e-mail complète." else null), NrFieldEvents({ email = it }),
                owner = appearance)
        NrTextField(NrFieldModel(secret, "Mot de passe", NrFieldKind.Password, imeAction = ImeAction.Done),
            NrFieldEvents({ secret = it }, KeyboardActions(onDone = { focus.clearFocus() })), owner = appearance)
        NrText(NrTextRole.Section, "Discussion du passage")
        NrTextField(NrFieldModel(message, "Votre réponse", NrFieldKind.Multiline),
            NrFieldEvents({ message = it }), owner = appearance)
        NrDivider()
        InlineFields()
    }
}

private const val MESSAGE_LINES = 4

@Composable
private fun InlineFields() {
    var query by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var sending by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val field = Modifier.fillMaxWidth().padding(vertical = NrSpace.sm)
    val search = NrInlineFieldSpec("Rechercher un lecteur", NrInlineKind.Search) { focus.clearFocus() }

    Column(verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        NrText(NrTextRole.Section, "Champs intégrés")
        NrInlineField(query, { query = it }, search, field)
        NrInlineField(notes, { notes = it }, NrInlineFieldSpec("Notes personnelles", NrInlineKind.Notes), field)
        NrSwitchRow(NrChoiceRow("Simuler un envoi en cours"), sending, { sending = it })
        NrInlineField(draft, { draft = it },
            NrInlineFieldSpec("Écrire un message", NrInlineKind.Message(MESSAGE_LINES, enabled = !sending)), field)
    }
}
