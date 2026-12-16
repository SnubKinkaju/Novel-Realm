package com.novelrealm.mobile.core.data.migration

import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.MigrationPickStore
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.BrowseRowsFixture
import com.novelrealm.mobile.core.data.source.browse.BrowsedSites
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.preference.settings.SourcePreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.store.plusAssign
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import java.io.File

/** The sites of the migrations of the tests: three in English, and one in French, a language not enabled. */
val MIGRATION_SITES = listOf(TestSite("alpha", "Alpha"), TestSite("beta", "Beta"), TestSite("gamma", "Gamma"),
    TestSite("lumiere", "Lumière", "fr"))

/**
 * The migration of the tests, under [folder] on [dispatcher]: the extensions of [MIGRATION_SITES] answering as
 * chikari.moe was recorded, the preferences of Explorer, those of the migration among them, and a database in memory
 * the matches are stored in.
 */
class MigrationTestbed(folder: File, dispatcher: CoroutineDispatcher, scope: CoroutineScope) {

    val preferences = SourcePreferences(InMemoryPreferenceStore(), deviceLanguage = "en")
    val picks = MigrationPickStore()
    val extensions = ExtensionsFixture(MIGRATION_SITES, folder, dispatcher)
    val registry = extensions.registry(preferences.addedExtensions, scope)

    // The database of the tests opens on the caller's thread, with nothing to wait for.
    val rows = runBlocking { BrowseRowsFixture(DatabaseFixture.open(), File(folder, "covers")) }

    private val sites = BrowsedSites(registry, extensions.index, preferences)

    val candidates = CandidateRepository(sites, GlobalSearchRepository(registry, preferences, rows.browsed, dispatcher),
        rows.candidates, dispatcher)

    /** Reads the index and adds the extensions of [added]; the sources are built once the scheduler runs. */
    suspend fun start(added: List<String> = MIGRATION_SITES.map { it.key }) {
        extensions.index.load()
        added.forEach { preferences.addedExtensions += it }
    }

    fun sourceId(name: String): Long = registry.getCatalogueSources().first { it.name == name }.id
}
