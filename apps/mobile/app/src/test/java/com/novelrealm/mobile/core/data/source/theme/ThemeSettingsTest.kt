package com.novelrealm.mobile.core.data.source.theme

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeEngine
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun json(text: String): JsonObject = Json.decodeFromString(JsonObject.serializer(), text)

private val THEME = ThemeDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "sample",
    engine = ThemeEngine("madara"),
    defaults = json("""{"page": {"size": 25, "path": "manga", "selectors": ["a", "b"]}}"""),
    vocabulary = json("""{"placeholders": ["Updating"], "status": {"completed": ["completed"]}}"""),
    filters = json("""{"orderBy": [{"label": "sort_popular", "value": "views"}]}"""),
)

private val SITE = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "site",
    name = "Site",
    language = "en",
    baseUrl = "https://site.test",
    theme = "sample",
)

private val VOCABULARY = ThemeVocabulary(
    placeholders = listOf("Updating"),
    status = StatusWords(
        completed = listOf("completed", "terminé"),
        ongoing = listOf("ongoing", "en cours"),
        hiatus = listOf("on hold"),
        cancelled = listOf("cancelled"),
    ),
)

@Serializable
private data class Sample(val page: Page = Page())

@Serializable
private data class Page(val size: Int = 0, val path: String = "default", val selectors: List<String> = emptyList())

class ThemeSettingsTest {

    @Test
    fun aSiteChangesOnlyTheKeysItWrites() {
        val settings = ThemeSettings(THEME, SITE.copy(overrides = json("""{"page": {"size": 10}}""")))

        assertEquals(Page(10, "manga", listOf("a", "b")), settings.decode(Sample.serializer()).page)
    }

    @Test
    fun aListIsReplacedExtendedOrSet() {
        val replaced = mergeJson(THEME.defaults, json("""{"page": {"selectors": ["c"]}}"""))
        val added = mergeJson(THEME.defaults, json("""{"page": {"selectors": {"add": ["c"]}}}"""))
        val set = mergeJson(THEME.defaults, json("""{"page": {"selectors": {"set": ["d"]}}}"""))

        assertEquals(json("""{"page": {"size": 25, "path": "manga", "selectors": ["c"]}}"""), replaced)
        assertEquals(json("""{"page": {"size": 25, "path": "manga", "selectors": ["a", "b", "c"]}}"""), added)
        assertEquals(json("""{"page": {"size": 25, "path": "manga", "selectors": ["d"]}}"""), set)
    }

    @Test
    fun aKeySetToNullFallsBackToTheDefaultOfTheEngine() {
        val settings = ThemeSettings(THEME, SITE.copy(overrides = json("""{"page": {"path": null}}""")))

        assertEquals("default", settings.decode(Sample.serializer()).page.path)
    }

    @Test
    fun theVocabularyAndTheFiltersOfTheSiteMergeOntoThoseOfTheTheme() {
        val site = SITE.copy(
            vocabulary = json("""{"placeholders": {"add": ["En cours de mise à jour"]}}"""),
            filters = json("""{"orderBy": [{"label": "Les plus lus", "value": "views"}]}"""),
        )

        val settings = ThemeSettings(THEME, site)

        assertEquals(listOf("Updating", "En cours de mise à jour"), settings.vocabulary.placeholders)
        assertEquals(SNovel.Status.COMPLETED, settings.vocabulary.statusOf("Completed"))
        assertEquals("Les plus lus", settings.filters.orderBy.single().label)
    }

    @Test
    fun aSectionReadsApartFromTheWhole() {
        val settings = ThemeSettings(THEME, SITE)

        assertEquals(Page(25, "manga", listOf("a", "b")), settings.decodeSection("page", Page.serializer()))
        assertEquals(Page(), settings.decodeSection("missing", Page.serializer()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aValueOfTheWrongTypeFailsBeforeTheSourceExists() {
        ThemeSettings(THEME, SITE.copy(overrides = json("""{"page": {"size": "large"}}"""))).decode(Sample.serializer())
    }

    @Test
    fun aPlaceholderIsFoundWhateverItsCase() {
        assertTrue(VOCABULARY.isPlaceholder("updating..."))
        assertFalse(VOCABULARY.isPlaceholder("Ada Quill"))
    }

    @Test
    fun eachStatusIsReadFromItsWords() {
        assertEquals(SNovel.Status.COMPLETED, VOCABULARY.statusOf("Terminé"))
        assertEquals(SNovel.Status.ONGOING, VOCABULARY.statusOf("OnGoing"))
        assertEquals(SNovel.Status.ON_HIATUS, VOCABULARY.statusOf("On Hold"))
        assertEquals(SNovel.Status.CANCELLED, VOCABULARY.statusOf("Cancelled"))
        assertEquals(SNovel.Status.UNKNOWN, VOCABULARY.statusOf("Soon"))
    }

    @Test
    fun theCompletedWordsAreTriedFirst() {
        assertEquals(SNovel.Status.COMPLETED, VOCABULARY.statusOf("Ongoing translation, completed in Korean"))
    }
}
