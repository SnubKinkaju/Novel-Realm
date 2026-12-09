package com.novelrealm.mobile.app.update

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

    AboutScreen(AboutNavigation(onBack, onLicenses) { updates.onAction(AppUpdateAction.Check) }, uiState.check.status(),
        modifier)
}

private fun UpdateCheck.status(): String? = when (this) {
    UpdateCheck.IDLE -> null
    UpdateCheck.RUNNING -> "Recherche…"
    UpdateCheck.UP_TO_DATE -> "Vous avez la dernière version"
    UpdateCheck.FAILED -> "Recherche impossible, réessayez plus tard"
}
