package com.novelrealm.mobile.feature.profile.shelf

import com.novelrealm.client.model.SharedShelfNovelResponse
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.feature.profile.paging.ProfilePage

data class SharedShelfUiState(val page: ProfilePage<SharedShelfNovelResponse>, val layout: LibraryDisplayMode)
