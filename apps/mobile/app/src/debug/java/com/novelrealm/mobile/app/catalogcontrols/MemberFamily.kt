package com.novelrealm.mobile.app.catalogcontrols

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.app.catalogbooks.CatalogBookDetail
import com.novelrealm.mobile.app.catalogbooks.catalogCard
import com.novelrealm.mobile.app.catalogscenes.books
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.choice.NrSegments
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.novel.BookRail
import com.novelrealm.mobile.core.ui.novel.BookRailItem
import com.novelrealm.mobile.core.ui.novel.BookRailSpec
import com.novelrealm.mobile.core.ui.novel.NovelGridActions
import com.novelrealm.mobile.core.ui.profilecard.FollowPill
import com.novelrealm.mobile.core.ui.profilecard.FollowPillSpec
import com.novelrealm.mobile.core.ui.profilecard.FollowRelation
import com.novelrealm.mobile.core.ui.profilecard.ProfileChip
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.core.ui.profilecard.ProfileHero
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeroStyle

private const val MEMBER_SINCE = 2026

internal val MemberFamily = CatalogFamily("Membres", "members", page = { this.MemberExample(it) })

@Composable
private fun NrAppearance.MemberExample(close: () -> Unit) {
    val appearance = this

    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val book = books.firstOrNull { it.title == opened }

    if (book != null) {
        appearance.CatalogBookDetail(catalogCard(book)) { opened = null }

        return
    }

    NrScreen(NrFrame.Detail(NrTopBarSpec("Membres", close))) { padding ->
        appearance.MemberContent({ opened = it }, Modifier.padding(padding))
    }
}

private enum class CatalogAudience { Member, Private }

@Composable
private fun NrAppearance.MemberContent(open: (String) -> Unit, modifier: Modifier = Modifier) {
    val appearance = this

    var audience by rememberSaveable { mutableStateOf(CatalogAudience.Member) }
    var relation by rememberSaveable { mutableStateOf(FollowRelation.None) }
    val choices = listOf(NrChoice(CatalogAudience.Member, "Membre"), NrChoice(CatalogAudience.Private, "Privé"))
    val banner = catalogCard(books.last()).coverUrl.takeIf { audience == CatalogAudience.Member }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrSegments(NrChoiceGroup(choices, audience), {
            audience = it
            relation = FollowRelation.None
        },
            Modifier.padding(horizontal = NrSpace.lg), owner = appearance)
        ProfileHero(ProfileHeader("Alix Marot", banner, null), ProfileHeroStyle(accent = "azure")) {
            NrText(NrTextRole.Headline, "Alix Marot")
            ProfileChip("Membre depuis mars $MEMBER_SINCE", Modifier.padding(top = NrSpace.sm))
            FollowPill(FollowPillSpec(relation, false), {
                relation = when {
                    relation != FollowRelation.None && relation != FollowRelation.Request -> FollowRelation.None
                    audience == CatalogAudience.Private -> FollowRelation.Pending
                    else -> FollowRelation.Following
                }
            }, Modifier.padding(top = NrSpace.lg))
        }

        if (audience == CatalogAudience.Member) {
            BookRail(BookRailSpec("Romans choisis", books.map {
                BookRailItem(it.title, catalogCard(it), NovelGridActions({ open(it.title) }))
            }), owner = appearance)
        }
    }
}
