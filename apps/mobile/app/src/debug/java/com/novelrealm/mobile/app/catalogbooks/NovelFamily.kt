package com.novelrealm.mobile.app.catalogbooks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.novelrealm.mobile.app.catalogscenes.CatalogBook
import com.novelrealm.mobile.app.catalogscenes.books
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.novel.BookRail
import com.novelrealm.mobile.core.ui.novel.BookRailItem
import com.novelrealm.mobile.core.ui.novel.BookRailSpec
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.novel.NovelGridActions
import com.novelrealm.mobile.core.ui.novel.NovelGridCard
import com.novelrealm.mobile.core.ui.novel.NrNovelCard
import com.novelrealm.mobile.core.ui.novel.NrNovelCardSpec
import com.novelrealm.mobile.core.ui.novel.NrNovelLayout
import com.novelrealm.mobile.core.ui.novel.ResumeHero
import com.novelrealm.mobile.core.ui.novel.ResumeHeroSpec

internal const val CATALOG_COVER_WIDTH = 0.55f
private const val CHAPTER_FRACTION = 0.38f

internal fun catalogCard(book: CatalogBook) =
    NovelGridCard(book.title, "android.resource://com.novelrealm.mobile/${book.art}", book.author)

internal val NovelFamily = CatalogFamily("Romans", "books", page = { this.NovelExample(it) })

@Composable
private fun NrAppearance.NovelExample(close: () -> Unit) {
    val appearance = this

    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var reading by rememberSaveable { mutableStateOf(false) }
    val missing = NovelGridCard("Le phare des absents", null, "Alix Marot")
    val chapter = "Chapitre 8 · La vigie"
    val book = books.firstOrNull { it.title == opened }?.let(::catalogCard) ?: missing

    if (opened != null) {
        appearance.CatalogBookDetail(book) { opened = null }

        return
    }

    val back = { if (reading) reading = false else close() }
    BackHandler(onBack = back)
    NrScreen(NrFrame.Detail(NrTopBarSpec(if (reading) chapter else "Romans", back))) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
            if (reading) {
                NrText(NrTextRole.Body, "La mer s’était retirée pendant la nuit.", Modifier.padding(NrSpace.lg))
            } else {
                ResumeHero(ResumeHeroSpec(catalogCard(books.first()), chapter, CHAPTER_FRACTION), { reading = true },
                    Modifier.padding(horizontal = NrSpace.lg), owner = appearance)
                CatalogBooks({ opened = it.title }, Modifier.padding(horizontal = NrSpace.lg), owner = appearance)
                BookRail(BookRailSpec("Dernières parutions", books.map {
                    BookRailItem(it.title, catalogCard(it), NovelGridActions({ opened = it.title }))
                }), owner = appearance)

                NrNovelCard(NrNovelCardSpec(missing, NrNovelLayout.List), NovelGridActions({ opened = missing.title }),
                    Modifier.padding(horizontal = NrSpace.lg), owner = appearance)
            }
        }
    }
}

@Composable
internal fun NrAppearance.CatalogBookDetail(book: NovelGridCard, close: () -> Unit) {
    BackHandler(onBack = close)
    NrScreen(NrFrame.Detail(NrTopBarSpec(book.title, close))) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(NrSpace.lg),
            verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            this@CatalogBookDetail.NovelCover(book.coverUrl, null, Modifier.fillMaxWidth(CATALOG_COVER_WIDTH))
            book.author?.let { NrText(NrTextRole.Body, it) }
        }
    }
}

@Composable
internal fun CatalogBooks(open: (CatalogBook) -> Unit, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(selected != null) { selected = null }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        NrText(NrTextRole.Section, "Sur les étagères")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NrLayout.gridGap)) {
            books.forEach { book ->
                val toggle = { selected = if (selected == book.title) null else book.title }
                NrNovelCard(NrNovelCardSpec(catalogCard(book), selected = selected?.let { it == book.title }),
                    NovelGridActions({ if (selected == null) open(book) else toggle() }, toggle), Modifier.weight(1f),
                        owner = owner)
            }
        }
    }
}
