package com.novelrealm.mobile.feature.profile.shelf

import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.feature.profile.paging.ProfilePage

data class SharedShelfUiState(val page: ProfilePage<ShowcaseNovelResponse>, val layout: LibraryLayout)
