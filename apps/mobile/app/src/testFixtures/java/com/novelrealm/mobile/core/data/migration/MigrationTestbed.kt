package com.novelrealm.mobile.core.data.migration

import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.data.migration.move.EditionMoveRepository
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.MigrationPickStore
import com.novelrealm.mobile.core.data.migration.settings.MigrationPreferencesStore
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import java.io.File

/** The sites of the migrations of the tests: three in English, and one in French, a language not enabled. */
val MIGRATION_SITES = listOf(TestSite("alpha", "Alpha"), TestSite("beta", "Beta"), TestSite("gamma", "Gamma"),
    TestSite("lumiere", "Lumière", "fr"))

/** What the server answers when a new novel is reported: the novel 2 and its edition 20. */
val REPORTED = ReportedSheet(novelId = 2, editionId = 20)

/**
 * The migration of the tests, under [folder] on [dispatcher]: the extensions of [MIGRATION_SITES] answering as
 * chikari.moe was recorded, the preferences of Explorer and of the migration, the library of the server over [api],
 * and the reports of the novels moved to, which [reported] answers, [sheets] records and [known] learns.
 */
class MigrationTestbed(folder: File, dispatcher: CoroutineDispatcher, scope: CoroutineScope) {

    val api = FakeLibraryEditionApi()
    val chapterApi = FakeChapterApi()
    val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")
    val migrationPreferences = MigrationPreferencesStore(InMemorySharedPreferences())
    val picks = MigrationPickStore()
    val extensions = ExtensionsFixture(MIGRATION_SITES, folder, dispatcher)
    val registry = extensions.registry(preferences.addedExtensions, scope)
    val sheets = mutableListOf<SourceSheet>()
    var reported: ReportedSheet? = REPORTED
    var known: List<Pair<SourcePage, ReportedSheet>> = emptyList()
        private set

    val candidates = CandidateRepository(registry, extensions.index,
        GlobalSearchRepository(registry, preferences, dispatcher), preferences, dispatcher)
    val editions = LibraryEditionRepository(api, LibraryMembership({ 1L }))
    private val sources = SourceNovelRepository(SourceBrowseRepository(registry, extensions.index, preferences,
        dispatcher), registry, dispatcher)

    val moves = EditionMoveRepository(editions, sources, { sheet ->
        sheets += sheet
        reported
    }, chapterApi, { page, sheet -> known = known + (page to sheet) })

    /** Reads the index and adds the extensions of [added]; the sources are built once the scheduler runs. */
    suspend fun start(added: List<String> = MIGRATION_SITES.map { it.key }) {
        extensions.index.load()
        added.forEach { preferences.setExtensionAdded(it, added = true) }
    }

    fun sourceId(name: String): Long = registry.getCatalogueSources().first { it.name == name }.id
}
