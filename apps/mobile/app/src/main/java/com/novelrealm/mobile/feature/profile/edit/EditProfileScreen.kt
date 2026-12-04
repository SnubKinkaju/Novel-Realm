package com.novelrealm.mobile.feature.profile.edit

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.designsystem.banner.ErrorBanner
import com.novelrealm.mobile.core.designsystem.banner.InfoBanner
import com.novelrealm.mobile.core.designsystem.settings.SettingsScaffold
import com.novelrealm.mobile.core.designsystem.settings.SettingsTopBar
import com.novelrealm.mobile.feature.profile.overview.AccountPlaceholder

private const val BIO_MIN_LINES = 4

private val FIELD_SHAPE = RoundedCornerShape(14.dp)
private val IMAGE_FORMATS_NOTICE = "Formats acceptés : JPG, PNG ou WebP. " +
    "Photo ${ImageKind.AVATAR.maxMegabytes} Mo max, bannière ${ImageKind.BANNER.maxMegabytes} Mo max."

/** The edition of the profile; the screen closes once the pseudo and the bio are saved. */
@Composable
fun EditProfileScreen(
    navigation: EditProfileNavigation,
    modifier: Modifier = Modifier,
    viewModel: EditProfileViewModel = viewModel(factory = EditProfileViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(navigation.onBack)

    LaunchedEffect(Unit) { viewModel.onAction(EditProfileAction.Refresh) }
    LaunchedEffect(uiState.savedSuccessfully) {
        if (uiState.savedSuccessfully) currentOnBack()
    }

    EditProfileContent(
        uiState = uiState,
        onAction = { action ->
            if (action == EditProfileAction.Back) navigation.onBack() else viewModel.onAction(action)
        },
        modifier = modifier,
    )
}

@Composable
internal fun EditProfileContent(
    uiState: EditProfileUiState,
    onAction: (EditProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolver = LocalContext.current.contentResolver
    // The system photo picker needs no permission: the user chooses the image themselves.
    val imagePickers = ImageKind.entries.associateWith { kind ->
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            uri?.let { onAction(EditProfileAction.UploadImage(kind, readImage(resolver, it))) }
        }
    }

    SettingsScaffold(
        topBar = SettingsTopBar(title = "Modifier le profil", onBack = { onAction(EditProfileAction.Back) }),
        modifier = modifier,
    ) {
        val user = uiState.user

        if (user == null) {
            AccountPlaceholder(error = uiState.error, onRetry = { onAction(EditProfileAction.Refresh) })
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                ProfileImageHeader(
                    user = user,
                    uploading = uiState.uploading,
                    onPick = { kind ->
                        imagePickers.getValue(kind).launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    },
                    onRemove = { onAction(EditProfileAction.DeleteImage(it)) },
                )

                ProfileForm(
                    uiState = uiState,
                    onDraftChange = { onAction(EditProfileAction.EditDraft(it)) },
                    onSave = { onAction(EditProfileAction.Save) },
                )
            }
        }
    }
}

@Composable
private fun ProfileForm(uiState: EditProfileUiState, onDraftChange: (ProfileDraft) -> Unit, onSave: () -> Unit) {
    val draft = uiState.draft

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        uiState.error?.let {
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
        SaveButton(isSaving = uiState.isSaving, enabled = uiState.canSave, onClick = onSave)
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

/**
 * Profile images stay small, the server capping them at a few megabytes, so they are read whole into memory. An
 * unreadable image is passed on empty.
 */
private fun readImage(resolver: ContentResolver, uri: Uri): PickedImage {
    val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()

    return if (bytes == null) PickedImage(ByteArray(0), null) else PickedImage(bytes, resolver.getType(uri))
}
