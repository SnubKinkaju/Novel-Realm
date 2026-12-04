package com.novelrealm.mobile.ui.profile

import com.novelrealm.mobile.data.local.PreferencesStore
import com.novelrealm.mobile.data.local.ThemeMode
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.UpdateProfileRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.repository.account.ImageKind
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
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

private const val CHAPTERS_READ = 42L
private const val IMAGE_SIZE = 64
private const val UPLOADED_BANNER = "/uploads/banner.png"
private val STATS = UserStatsDto(chaptersRead = CHAPTERS_READ)
private val ACCOUNT = UserDto(
    id = 1,
    pseudo = "Lia",
    email = "lia@example.org",
    bio = "Lectrice du soir",
    avatarUrl = "/uploads/avatar.png",
    preferences = buildJsonObject { put("themeMode", JsonPrimitive("dark")) },
)

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var accountFailure: IOException? = null
    private var lastProfileUpdate: UpdateProfileRequestDto? = null
    private val uploadedImages = mutableListOf<String>()
    private val deletedImages = mutableListOf<String>()

    private val userApi = FakeUserApi().apply {
        onGetMe = { accountFailure?.let { throw it } ?: ACCOUNT }
        onGetMyStats = { STATS }
        onUpdateProfile = { body ->
            lastProfileUpdate = body
            ACCOUNT.copy(pseudo = body.pseudo ?: ACCOUNT.pseudo, bio = body.bio)
        }
        onUpdatePreferences = { ACCOUNT }
        onUploadImage = { image, _ ->
            uploadedImages += image
            ACCOUNT.copy(bannerUrl = UPLOADED_BANNER)
        }
        onDeleteImage = { image ->
            deletedImages += image
            ACCOUNT.copy(avatarUrl = null)
        }
    }

    private fun TestScope.createViewModel(): ProfileViewModel {
        val preferencesStore = PreferencesStore(InMemorySharedPreferences(), backgroundScope) {
            ApiResult.Success(Unit)
        }
        return ProfileViewModel(UserRepository(userApi), preferencesStore)
    }

    @Test
    fun refreshShowsTheAccountWithItsStatsAndAppliesItsPreferences() = runTest {
        val viewModel = createViewModel()
        assertTrue(viewModel.state.value.isLoading)

        viewModel.refresh()

        val state = viewModel.state.value
        assertEquals(ACCOUNT, state.user)
        assertEquals(STATS, state.stats)
        assertFalse(state.isLoading)
        assertEquals(ProfileDraft(pseudo = "Lia", bio = "Lectrice du soir"), state.draft)
        assertEquals(ThemeMode.DARK, viewModel.preferences.value.themeMode)
    }

    @Test
    fun refreshingTheSameAccountKeepsTheDraftBeingTyped() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.editDraft(ProfileDraft(pseudo = "Liane", bio = ""))
        viewModel.refresh()

        assertEquals(ProfileDraft(pseudo = "Liane", bio = ""), viewModel.state.value.draft)
    }

    @Test
    fun aFailedRefreshWithNoKnownAccountSaysWhy() = runTest {
        accountFailure = IOException("timeout")
        val viewModel = createViewModel()

        viewModel.refresh()

        assertNull(viewModel.state.value.user)
        assertFalse(viewModel.state.value.isLoading)
        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.state.value.error)
    }

    @Test
    fun onlyAValidChangedDraftCanBeSavedAndTypingPastTheLimitIsIgnored() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()
        assertFalse(viewModel.state.value.canSave)

        viewModel.editDraft(ProfileDraft(pseudo = "Li", bio = "Lectrice du soir"))
        assertEquals("Au moins 3 caractères", viewModel.state.value.draft.pseudoError)
        assertFalse(viewModel.state.value.canSave)

        viewModel.editDraft(ProfileDraft(pseudo = "L".repeat(PSEUDO_INPUT_LIMIT + 1), bio = ""))
        assertEquals("Li", viewModel.state.value.draft.pseudo)

        viewModel.editDraft(ProfileDraft(pseudo = "Liane", bio = "Lectrice du soir"))
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun savingSendsTheTrimmedPseudoAndTheBioAsTyped() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.editDraft(ProfileDraft(pseudo = "  Liane ", bio = ""))

        viewModel.saveProfile()

        assertEquals(UpdateProfileRequestDto(pseudo = "Liane", bio = ""), lastProfileUpdate)
        assertTrue(viewModel.state.value.savedSuccessfully)
        assertFalse(viewModel.state.value.isSaving)
    }

    @Test
    fun aNewImageShowsTheAccountTheServerReturnsAndFreesTheUploadSlot() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.uploadImage(ImageKind.BANNER, ByteArray(IMAGE_SIZE), mimeType = "image/png")

        assertEquals(listOf("banner"), uploadedImages)
        assertEquals(UPLOADED_BANNER, viewModel.state.value.user?.bannerUrl)
        assertNull(viewModel.state.value.uploading)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun anImageOverItsLimitIsRefusedWithItsLimitWithoutCallingTheServer() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.uploadImage(ImageKind.AVATAR, ByteArray(oversized(ImageKind.AVATAR)), "image/png")
        assertEquals("La photo de profil ne doit pas dépasser 2 Mo.", viewModel.state.value.error)

        viewModel.uploadImage(ImageKind.BANNER, ByteArray(oversized(ImageKind.BANNER)), "image/png")
        assertEquals("La bannière ne doit pas dépasser 4 Mo.", viewModel.state.value.error)
        assertEquals(emptyList<String>(), uploadedImages)
        assertNull(viewModel.state.value.uploading)
    }

    @Test
    fun anUnreadableImageIsRefusedWithoutCallingTheServer() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.uploadImage(ImageKind.AVATAR, ByteArray(0), mimeType = null)

        assertEquals("Image illisible. Choisis un autre fichier.", viewModel.state.value.error)
        assertEquals(emptyList<String>(), uploadedImages)
    }

    @Test
    fun removingAnImageShowsTheAccountTheServerReturns() = runTest {
        val viewModel = createViewModel()
        viewModel.refresh()

        viewModel.deleteImage(ImageKind.AVATAR)

        assertEquals(listOf("avatar"), deletedImages)
        assertNull(viewModel.state.value.user?.avatarUrl)
    }

    private fun oversized(kind: ImageKind): Int = (kind.maxBytes + 1).toInt()
}
