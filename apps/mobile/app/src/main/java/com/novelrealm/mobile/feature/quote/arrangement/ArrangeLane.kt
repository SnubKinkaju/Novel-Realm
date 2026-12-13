package com.novelrealm.mobile.feature.quote.arrangement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.StageContext

/** The layout tool: what a finger does on the card, and the way back to the template's layout once a block moved. */
@Composable
internal fun ArrangeLane(context: StageContext, modifier: Modifier = Modifier) {
    val hint = stringResource(R.string.quote_arrange_drag_hint)
    val reset = stringResource(R.string.quote_arrange_reset_label)
    val moved = context.state.card?.layout?.isNotEmpty() == true
    val status = if (moved) NrButtonStatus.Ready else NrButtonStatus.Disabled

    Column(modifier, Arrangement.spacedBy(NrSpace.xs), Alignment.CenterHorizontally) {
        CompositionLocalProvider(LocalContentColor provides context.appearance.colors.inkMuted) {
            NrText(NrTextRole.Meta, hint)
        }

        NrButton(NrButtonSpec(reset, NrButtonKind.Text, status, Icons.Outlined.RestartAlt),
            { context.onAction(ForgeAction.Edit(CardEdit.ResetLayout)) })
    }
}
