package com.novelrealm.mobile.app.notify.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Asks Android for the permission to notify, from Android 13 on, once [canAsk]: the root lets it once signed in, so
 * that the request follows the sign-in, and never over the update prompt. The answer needs no handling here: back in
 * the app, the server learns of it with the state of the channels.
 */
@Composable
fun NotificationPermissionPanel(
    canAsk: Boolean,
    viewModel: NotificationPermissionViewModel = viewModel(factory = NotificationPermissionViewModel.Factory),
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val shouldAsk = canAsk && !uiState.asked && !isGranted(context)

    LaunchedEffect(shouldAsk) {
        if (shouldAsk) {
            viewModel.onAction(NotificationPermissionAction.Asked)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun isGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
