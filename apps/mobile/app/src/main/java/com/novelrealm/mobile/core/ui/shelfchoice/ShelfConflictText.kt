package com.novelrealm.mobile.core.ui.shelfchoice

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

internal fun ShelfRestoration.Conflict.toUiText() = UiText.Resource(when (this) {
    ShelfRestoration.Conflict.NameTaken -> R.string.ui_shelf_name_taken_message
    ShelfRestoration.Conflict.ShelfDeleted -> R.string.ui_shelf_deleted_message
    ShelfRestoration.Conflict.PlacementChanged -> R.string.ui_shelf_placement_changed_message
})
