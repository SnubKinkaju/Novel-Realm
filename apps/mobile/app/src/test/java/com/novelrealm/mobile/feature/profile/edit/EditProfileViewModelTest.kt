package com.novelrealm.mobile.feature.profile.edit

import com.novelrealm.client.model.UpdateProfileRequest
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val IMAGE_SIZE = 64
private const val UPLOADED_BANNER = "/uploads/banner.png"
private val ACCOUNT = user(id = 1, pseudo = "Lia", email = "lia@example.org").copy(
    bio = "Lectrice du soir",
    avatarUrl = "/uploads/avatar.png",
    preferences = buildJsonObject { put("themeMode", JsonPrimitive("dark")) },
)

class EditProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var lastProfileUpdate: UpdateProfileRequest? = null
    private val uploadedImages = mutableListOf<ImageKind>()
    private val deletedImages = mutableListOf<ImageKind>()
    private lateinit var preferencesStore: PreferencesStore

    private val profileApi = FakeProfileApi().apply {
        onMe = { ACCOUNT }
        onUpdateMe = { body ->
            lastProfileUpdate = body
            ACCOUNT.copy(pseudo = body.pseudo ?: ACCOUNT.pseudo, bio = body.bio)
        }

        onUploadImage = { image, _ ->
            uploadedImages += image
            ACCOUNT.copy(bannerUrl = UPLOADED_BANNER)
        }

        onDeleteImage = { image ->
            deletedImages += image
            ACCOUNT.copy(avatarUrl = null)
        }
    }

    private fun TestScope.createViewModel(): EditProfileViewModel {
        preferencesStore = PreferencesStore(InMemorySharedPreferences(), backgroundScope) { ApiResult.Success(Unit) }

        return EditProfileViewModel(userRepository(profileApi = profileApi), preferencesStore)
    }

    private fun TestScope.loadedViewModel(): EditProfileViewModel =
        createViewModel().apply { onAction(EditProfileAction.Refresh) }

    @Test
    fun refreshSeedsTheDraftWithTheAccountAndAppliesItsPreferences() = runTest {
        val viewModel = loadedViewModel()

        assertEquals(ACCOUNT, viewModel.uiState.value.user)
        assertEquals(ProfileDraft(pseudo = "Lia", bio = "Lectrice du soir"), viewModel.uiState.value.draft)
        assertEquals(ThemeMode.DARK, preferencesStore.state.value.themeMode)
    }

    @Test
    fun refreshingTheSameAccountKeepsTheDraftBeingTyped() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(EditProfileAction.EditDraft(ProfileDraft(pseudo = "Liane", bio = "")))
        viewModel.onAction(EditProfileAction.Refresh)

        assertEquals(ProfileDraft(pseudo = "Liane", bio = ""), viewModel.uiState.value.draft)
    }

    @Test
    fun onlyAValidChangedDraftCanBeSavedAndTypingPastTheLimitIsIgnored() = runTest {
        val viewModel = loadedViewModel()
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onAction(EditProfileAction.EditDraft(ProfileDraft(pseudo = "Li", bio = "Lectrice du soir")))
        assertEquals("Au moins 3 caractères", viewModel.uiState.value.draft.pseudoError)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onAction(EditProfileAction.EditDraft(ProfileDraft(pseudo = "L".repeat(PSEUDO_INPUT_LIMIT + 1))))
        assertEquals("Li", viewModel.uiState.value.draft.pseudo)

        viewModel.onAction(EditProfileAction.EditDraft(ProfileDraft(pseudo = "Liane", bio = "Lectrice du soir")))
        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun savingSendsTheTrimmedPseudoAndTheBioAsTyped() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(EditProfileAction.EditDraft(ProfileDraft(pseudo = "  Liane ", bio = "")))
        viewModel.onAction(EditProfileAction.Save)

        assertEquals(UpdateProfileRequest(pseudo = "Liane", bio = ""), lastProfileUpdate)
        assertTrue(viewModel.uiState.value.savedSuccessfully)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun aNewImageShowsTheAccountTheServerReturnsAndFreesTheUploadSlot() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(upload(ImageKind.BANNER, ByteArray(IMAGE_SIZE), mimeType = "image/png"))

        assertEquals(listOf(ImageKind.BANNER), uploadedImages)
        assertEquals(UPLOADED_BANNER, viewModel.uiState.value.user?.bannerUrl)
        assertNull(viewModel.uiState.value.uploading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun anImageOverItsLimitIsRefusedWithItsLimitWithoutCallingTheServer() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(upload(ImageKind.AVATAR, ByteArray(oversized(ImageKind.AVATAR)), "image/png"))
        assertEquals("La photo de profil ne doit pas dépasser 2 Mo.", viewModel.uiState.value.error)

        viewModel.onAction(upload(ImageKind.BANNER, ByteArray(oversized(ImageKind.BANNER)), "image/png"))
        assertEquals("La bannière ne doit pas dépasser 4 Mo.", viewModel.uiState.value.error)
        assertEquals(emptyList<ImageKind>(), uploadedImages)
        assertNull(viewModel.uiState.value.uploading)
    }

    @Test
    fun anUnreadableImageIsRefusedWithoutCallingTheServer() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(upload(ImageKind.AVATAR, ByteArray(0), mimeType = null))

        assertEquals("Image illisible. Choisis un autre fichier.", viewModel.uiState.value.error)
        assertEquals(emptyList<ImageKind>(), uploadedImages)
    }

    @Test
    fun removingAnImageShowsTheAccountTheServerReturns() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onAction(EditProfileAction.DeleteImage(ImageKind.AVATAR))

        assertEquals(listOf(ImageKind.AVATAR), deletedImages)
        assertNull(viewModel.uiState.value.user?.avatarUrl)
    }

    private fun upload(kind: ImageKind, bytes: ByteArray, mimeType: String?) =
        EditProfileAction.UploadImage(kind, PickedImage(bytes, mimeType))

    private fun oversized(kind: ImageKind): Int = (kind.maxBytes + 1).toInt()
}
