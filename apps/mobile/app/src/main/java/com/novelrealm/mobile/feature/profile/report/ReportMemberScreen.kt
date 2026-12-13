package com.novelrealm.mobile.feature.profile.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.field.rememberDraftFieldState
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.navigation.MoveWhenResumed

@Composable
fun ReportMemberScreen(route: ReportMemberRoute, navigation: ReportMemberNavigation, modifier: Modifier = Modifier,
    viewModel: ReportMemberViewModel = viewModel(factory = ReportMemberViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val field = rememberDraftFieldState(state.reason)
    val status = when {
        state.busy -> NrButtonStatus.Loading
        state.reason.isBlank() -> NrButtonStatus.Disabled
        else -> NrButtonStatus.Ready
    }

    MoveWhenResumed(state.sent) { navigation.onBack() }
    NrScreen(
        NrFrame.Detail(NrTopBarSpec(stringResource(R.string.profile_report_title, route.pseudo), navigation.onBack)),
        modifier,
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(NrSpace.lg),
            verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
            NrTextField(NrFieldModel(field.value, stringResource(R.string.profile_report_reason_label),
                NrFieldKind.Multiline, enabled = !state.busy,
                error = state.error?.resolve()),
                NrFieldEvents({ value ->
                    if (value.text.length <= MAX_REPORT_REASON) {
                        field.edit(value)?.let { viewModel.onAction(ReportMemberAction.Edit(it)) }
                    }
                }))
            NrButton(NrButtonSpec(stringResource(R.string.profile_report_submit_label), state = status),
                { viewModel.onAction(ReportMemberAction.Send) }, Modifier.fillMaxWidth())
        }
    }
}
