package com.novelrealm.mobile.core.designsystem.row

data class NrRowSpec(
    val title: String,
    val supporting: String? = null,
    val overline: String? = null,
    val onClick: (() -> Unit)? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val onLongClick: (() -> Unit)? = null,
    val subdued: Boolean = false,
    val clickLabel: String? = null,
)
