package com.novelrealm.mobile.core.ui.shelfchoice

import com.novelrealm.client.model.ShelfRowResponse

internal data class ShelfChoice(val shelves: List<ShelfRowResponse>, val initialIds: Set<Long>,
    val enabled: Boolean, val error: String? = null)
