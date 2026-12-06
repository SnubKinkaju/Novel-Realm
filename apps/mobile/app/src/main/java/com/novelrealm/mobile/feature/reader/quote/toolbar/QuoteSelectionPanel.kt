package com.novelrealm.mobile.feature.reader.quote.toolbar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.feature.reader.passage.text.passagesKey
import com.novelrealm.mobile.feature.reader.quote.handles.SelectionHandles
import com.novelrealm.mobile.feature.reader.quote.handles.rememberSelectionViewportState
import com.novelrealm.mobile.feature.reader.quote.motion.SelectionGlow

@Composable
internal fun QuoteSelectionPanel(
    screen: ReaderScreenState,
    showComments: Boolean,
    viewModel: PassageSocialViewModel = viewModel(
        key = passagesKey(screen.chapterId),
        factory = PassageSocialViewModel.factory(screen.chapterId),
    ),
    owner: NrAppearance = materialAppearance(),
) {
    val quote = screen.quote
    val viewport = rememberSelectionViewportState(quote, screen.scroll)

    BackHandler(enabled = quote.active, onBack = quote::clear)
    Box(Modifier.fillMaxSize()) {
        SelectionGlow(
            motion = quote.motion,
            bloomAt = { quote.motion.origin?.minus(Offset(0f, screen.scroll.value.toFloat())) },
            modifier = Modifier.fillMaxSize(),
            owner = owner,
        )

        Box(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .clipToBounds()
                .onGloballyPositioned { viewport.bounds = Rect(it.positionInRoot(), it.size.toSize()) },
        ) {
            SelectionHandles(viewport, owner = owner)
            owner.QuoteToolbar(viewport, showComments) { index ->
                quote.clear()
                viewModel.onAction(PassageSocialAction.OpenThread(index))
            }
        }
    }
}
