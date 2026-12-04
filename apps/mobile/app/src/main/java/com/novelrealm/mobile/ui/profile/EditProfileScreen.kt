package com.novelrealm.mobile.ui.profile

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.repository.account.ImageKind
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.banner.ErrorBanner
import com.novelrealm.mobile.ui.banner.InfoBanner
import com.novelrealm.mobile.ui.settings.SettingsScaffold
import com.novelrealm.mobile.ui.settings.SettingsTopBar

private const val BIO_MIN_LINES = 4

private val FIELD_SHAPE = RoundedCornerShape(14.dp)
private val IMAGE_FORMATS_NOTICE = "Formats acceptés : JPG, PNG ou WebP. " +
    "Photo ${ImageKind.AVATAR.maxMegabytes} Mo max, bannière ${ImageKind.BANNER.maxMegabytes} Mo max."

/**
 * The edition of the profile. An image is sent as soon as it is picked, with no draft image to manage, while the pseudo
 * and the bio wait for the save button; the screen closes once they are saved.
 */
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel {
        ProfileViewModel(ServiceLocator.userRepository, ServiceLocator.preferencesStore)
    },
) {
    val state by viewModel.state.collectAsState()
    val currentOnBack by rememberUpdatedState(onBack)
    val resolver = LocalContext.current.contentResolver

    LaunchedEffect(Unit) { viewModel.refresh() }
    LaunchedEffect(state.savedSuccessfully) {
        if (state.savedSuccessfully) currentOnBack()
    }

    // The system photo picker needs no permission: the user chooses the image themselves.
    val imagePickers = ImageKind.entries.associateWith { kind ->
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            uri?.let {
                val image = readImage(resolver, it)
                viewModel.uploadImage(kind, image.bytes, image.mimeType)
            }
        }
    }

    SettingsScaffold(topBar = SettingsTopBar(title = "Modifier le profil", onBack = onBack), modifier = modifier) {
        AccountContent(state = state, onRetry = viewModel::refresh) { user ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                ProfileImageEditor(
                    user = user,
                    uploading = state.uploading,
                    onPick = { kind ->
                        imagePickers.getValue(kind).launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    },
                    onRemove = viewModel::deleteImage,
                )

                ProfileForm(state = state, onDraftChange = viewModel::editDraft, onSave = viewModel::saveProfile)
            }
        }
    }
}

@Composable
private fun ProfileForm(state: ProfileUiState, onDraftChange: (ProfileDraft) -> Unit, onSave: () -> Unit) {
    val draft = state.draft

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        state.error?.let {
            ErrorBanner(it)
            Spacer(Modifier.height(16.dp))
        }

        Text(
            text = "Identité",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = draft.pseudo,
            onValueChange = { onDraftChange(draft.copy(pseudo = it)) },
            label = { Text("Pseudo") },
            supportingText = {
                Text(
                    draft.pseudoError
                        ?: "Visible par les autres lecteurs · ${draft.pseudoLength}/$PSEUDO_MAX_LENGTH",
                )
            },
            isError = draft.pseudoError != null,
            singleLine = true,
            shape = FIELD_SHAPE,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = draft.bio,
            onValueChange = { onDraftChange(draft.copy(bio = it)) },
            label = { Text("Bio") },
            supportingText = { Text("${draft.bio.length}/$BIO_MAX_LENGTH · laisse vide pour l'effacer") },
            minLines = BIO_MIN_LINES,
            shape = FIELD_SHAPE,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        SaveButton(isSaving = state.isSaving, enabled = state.canSave, onClick = onSave)
        Spacer(Modifier.height(12.dp))
        InfoBanner(IMAGE_FORMATS_NOTICE)
        Spacer(Modifier.height(32.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SaveButton(isSaving: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = FIELD_SHAPE,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text("Enregistrer", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private class PickedImage(val bytes: ByteArray, val mimeType: String?)

/**
 * Profile images stay small, the server capping them at a few megabytes, so they are read whole into memory. An
 * unreadable image is passed on empty: the ViewModel rejects it with the message the user sees.
 */
private fun readImage(resolver: ContentResolver, uri: Uri): PickedImage {
    val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()

    return if (bytes == null) PickedImage(ByteArray(0), null) else PickedImage(bytes, resolver.getType(uri))
}
