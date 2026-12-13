package com.novelrealm.mobile.app.recents

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabRow
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabs
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.notification.NotificationBell

/**
 * The bar of « Récents », still while the pages slide under it. A page's mode replaces it; otherwise the title and the
 * bell frame the actions of the settled page. The tabs stay under it, the indicator following the finger, and wait
 * while a mode holds the pages, as Mihon's categories wait for a selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentsBar(spec: RecentsBarSpec, modifier: Modifier = Modifier) {
    val idle = spec.mode == null
    val pageLabels = listOf(stringResource(R.string.app_recents_new_chapters_label),
        stringResource(R.string.app_recents_history_label))

    Column(modifier) {
        if (spec.mode != null) {
            spec.mode.invoke()
        } else {
            AppBar(stringResource(R.string.common_recents_title), options = AppBarOptions(
                windowInsets = NoInsets, actions = {
                    SettledActions(spec)
                    NotificationBell(spec.bell)
                }))
        }

        val tabs = RecentsTab.entries.mapIndexed { index, _ -> CountedTab(pageLabels[index], enabled = idle) }
        NrPagerTabRow(NrPagerTabs(tabs, spec.pager,
            pinned = true, scrollable = true))
    }
}

/** The actions of the page the pager settled on, which change with a short crossfade once a swipe ends. */
@Composable
private fun SettledActions(spec: RecentsBarSpec) {
    val motion = materialAppearance().motion

    AnimatedContent(spec.pager.settledPage, transitionSpec = {
        fadeIn(motion.effect()) togetherWith fadeOut(motion.effect())
    }, contentAlignment = Alignment.CenterEnd, label = "recents actions") { page ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            spec.bars[RecentsTab.entries[page]]?.actions?.invoke(this)
        }
    }
}
