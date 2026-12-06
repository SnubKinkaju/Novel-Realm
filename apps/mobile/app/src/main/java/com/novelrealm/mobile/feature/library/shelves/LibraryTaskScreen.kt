package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.library.manage.AddDestination
import com.novelrealm.mobile.feature.library.manage.ShelfManager
import com.novelrealm.mobile.feature.library.options.LibrarySettingsSheet
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryViewModel

@Composable
fun LibraryTaskScreen(
    route: LibraryTaskRoute,
    navigation: LibraryTaskNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        if (state.summary == null || route.task == LibraryTask.File || route.task == LibraryTask.Manage) {
            viewModel.onAction(LibraryAction.Refresh)
        }

        onStopOrDispose {}
    }

    when (route.task) {
        LibraryTask.Manage -> ShelfManager(state, navigation, viewModel::onAction, modifier)
        LibraryTask.File -> CategoryDialog(state, navigation.onBack, { navigation.onOpen(LibraryTask.Manage) },
            viewModel::onAction)
        LibraryTask.Filters, LibraryTask.Display -> LibrarySettingsSheet(state, navigation.onBack, viewModel::onAction)
        LibraryTask.Destination -> AddDestination(state, navigation.onBack, viewModel::onAction, modifier)
    }
}
