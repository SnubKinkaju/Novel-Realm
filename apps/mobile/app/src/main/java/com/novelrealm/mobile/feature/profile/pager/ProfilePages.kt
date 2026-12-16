package com.novelrealm.mobile.feature.profile.pager

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.SharedShelfResponse
import com.novelrealm.mobile.feature.profile.activity.ProfileActivityPanel
import com.novelrealm.mobile.feature.profile.comments.ProfileCommentsPanel
import com.novelrealm.mobile.feature.profile.ownshelf.OwnShelvesPanel
import com.novelrealm.mobile.feature.profile.quotes.panel.ProfileQuotesPanel
import com.novelrealm.mobile.feature.profile.shelf.ProfileLibraryPanel
import com.novelrealm.mobile.feature.profile.stats.ProfileStatsPanel

@Composable
fun ProfilePageContent(page: ProfileTabPage, args: ProfileTabArgs, shelves: List<SharedShelfResponse>,
    modifier: Modifier = Modifier) {
    val tab = args.copy(onlyYou = page.onlyYou)

    when (page.tab) {
        ProfileTab.Quotes -> ProfileQuotesPanel(tab, modifier)
        ProfileTab.Comments -> ProfileCommentsPanel(tab, modifier)
        ProfileTab.Activity -> ProfileActivityPanel(tab, modifier)
        ProfileTab.Library -> if (args.member.owner && !args.member.preview) {
            OwnShelvesPanel(tab, modifier)
        } else {
            ProfileLibraryPanel(tab, shelves, modifier)
        }
        ProfileTab.Stats -> ProfileStatsPanel(tab, modifier)
    }
}
