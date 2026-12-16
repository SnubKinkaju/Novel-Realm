package com.novelrealm.mobile.feature.novel.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.novel.page.NovelPage
import com.novelrealm.mobile.feature.novel.page.NovelPageInput

/** The one page of a novel, by its local id, whichever screen opened it. */
@Composable
fun NovelScreen(navigation: NovelNavigation, modifier: Modifier = Modifier,
    viewModel: NovelViewModel = viewModel(factory = NovelViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    NovelPage(NovelPageInput(state, viewModel::onAction, navigation), modifier)
    NovelDialogs(state, viewModel::onAction, navigation)
}
