package com.novelrealm.mobile.feature.quote.gallery.chrome

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryAction
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryCommand
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryItem
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryNotice
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryUiState

/**
 * « Télécharger »: on Android 8 and 9 the gallery needs the storage permission, asked at the gesture; refused, the
 * item is saved in a file the member chooses.
 */
@Composable
internal fun rememberGallerySave(state: GalleryUiState, onAction: (GalleryAction) -> Unit): () -> Unit {
    val context = LocalContext.current
    val latest = rememberUpdatedState(onAction)
    val chapter = (state.current as? GalleryItem.Card)?.passage?.chapter
    val document = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(CardMediaRepository.MIME)) {
        latest.value(GalleryAction.Document(it))
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) latest.value(GalleryAction.Run(GalleryCommand.SAVE))
        else document.launch(CardMediaRepository.filename(chapter))
    }

    return {
        val granted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || ContextCompat.checkSelfPermission(context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

        if (granted) latest.value(GalleryAction.Run(GalleryCommand.SAVE))
        else permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
}

/** Starts the share sheet the ViewModel prepared, once, and buzzes when a download is done or fails. */
@Composable
internal fun GalleryEffects(state: GalleryUiState, onAction: (GalleryAction) -> Unit) {
    val context = LocalContext.current
    val latest = rememberUpdatedState(onAction)
    val haptics = rememberNrHaptics()

    LaunchedEffect(state.send) {
        val intent = state.send ?: return@LaunchedEffect

        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Unit
        }

        latest.value(GalleryAction.Consumed)
    }

    LaunchedEffect(state.notice) {
        when (state.notice) {
            GalleryNotice.SAVED -> haptics.confirm()
            GalleryNotice.SAVE_FAILED, GalleryNotice.SHARE_FAILED -> haptics.reject()
            null -> Unit
        }
    }
}

/** The status bar follows the chrome: hidden with it, a swipe from the edge shows it a moment. */
@Composable
internal fun StatusBarShown(shown: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current

    DisposableEffect(window, view, shown) {
        val bars = WindowCompat.getInsetsController(window, view)

        if (shown) {
            bars.show(WindowInsetsCompat.Type.statusBars())
        } else {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.statusBars())
        }

        onDispose { bars.show(WindowInsetsCompat.Type.statusBars()) }
    }
}
