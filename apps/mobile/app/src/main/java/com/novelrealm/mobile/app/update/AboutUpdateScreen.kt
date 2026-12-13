package com.novelrealm.mobile.app.update

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.settings.about.AboutNavigation
import com.novelrealm.mobile.feature.settings.about.AboutScreen

/**
 * About, with its "Rechercher une mise à jour" bound to the update prompt of the activity: a release found opens that
 * prompt over the settings, and the row says when there is none.
 */
@Composable
fun AboutUpdateScreen(
    onBack: (() -> Unit)?,
    onLicenses: () -> Unit,
    modifier: Modifier = Modifier,
    updates: AppUpdateViewModel = viewModel(
        checkNotNull(LocalActivity.current as? ComponentActivity),
        factory = AppUpdateViewModel.Factory,
    ),
) {
    val uiState by updates.uiState.collectAsStateWithLifecycle()

    val statusId = uiState.check.status()
    val status = if (statusId == null) null else stringResource(statusId)
    AboutScreen(AboutNavigation(onBack, onLicenses) { updates.onAction(AppUpdateAction.Check) }, status,
        modifier)
}

private fun UpdateCheck.status(): Int? = when (this) {
    UpdateCheck.IDLE -> null
    UpdateCheck.RUNNING -> R.string.app_update_checking_state
    UpdateCheck.UP_TO_DATE -> R.string.app_update_latest_version_state
    UpdateCheck.FAILED -> R.string.app_update_check_failed_message
}
