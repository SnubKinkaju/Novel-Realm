package com.novelrealm.mobile.core.ui.mentionpicker

import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal object MentionPickerStyle {
    val Shape = NrShape.medium
    val ShadowElevation = NrSpace.sm
    val TonalElevation = NrSpace.none
    val BorderWidth = NrLayout.hairline
    const val BORDER_ALPHA = 0.12f

    val RowHeight = NrSize.row
    val AvatarSize = NrSize.iconState
    val RowPadding = NrSpace.md
    val AvatarGap = NrSpace.md
    val ListPadding = NrSpace.xs

    const val VISIBLE_ROWS = 4.5f

    const val SKELETON_ROWS = 3
    val SkeletonPseudoWidth = NrSize.field * 2
    val SkeletonRoleWidth = NrSize.twoLineRow
    val SkeletonBarHeight = NrSpace.sm
    const val SKELETON_ALPHA_LOW = 0.06f
    const val SKELETON_ALPHA_HIGH = 0.14f
    const val SKELETON_PULSE_MILLIS = 700

    const val ENTER_MILLIS = 160
    const val EXIT_MILLIS = 110
    const val ENTER_SCALE = 0.96f
    const val ROLE_ALPHA = 0.85f
}
