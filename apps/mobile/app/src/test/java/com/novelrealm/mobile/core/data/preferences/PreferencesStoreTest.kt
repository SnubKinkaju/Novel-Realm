package com.novelrealm.mobile.core.data.preferences

import app.cash.turbine.test
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DEBOUNCE_MILLISECONDS = 1200L
private const val UNSUPPORTED_FONT = "dyslexic"
private const val CUSTOM_FONT_SIZE = 22

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesStoreTest {

    private val storage = InMemorySharedPreferences()
    private val sent = mutableListOf<JsonObject>()
    private var failSends = false

    @Test
    fun aBurstOfChangesIsSentOnceAfterTheDebounce() = runTest {
        val store = newStore()

        store.setThemeMode(ThemeMode.DARK)
        store.setAccent(AccentId.EMERALD)
        advanceTimeBy(DEBOUNCE_MILLISECONDS - 1)
        assertTrue(sent.isEmpty())

        passTheDebounce()
        assertEquals(1, sent.size)
        assertEquals("dark", sent.single().text("themeMode"))
        assertEquals("emerald", sent.single().text("accent"))
    }

    @Test
    fun theSentObjectKeepsTheKeysOfTheWebClient() = runTest {
        val store = newStore()
        store.hydrateFromRemote(json("""{"fg":"#ffffff","reader":{"widthId":"wide","fontId":"serif"}}"""))

        store.setAccent(AccentId.AZURE)
        passTheDebounce()

        val payload = sent.single()
        assertEquals("#ffffff", payload.text("fg"))
        assertEquals("wide", payload.reader().text("widthId"))
        assertEquals("serif", payload.reader().text("fontId"))
        assertEquals("azure", payload.text("accent"))
    }

    @Test
    fun theAccountOverridesOnlyTheKeysItHoldsWithinTheirRanges() = runTest {
        val store = newStore()

        store.state.test {
            assertEquals(AppPreferences.DEFAULT, awaitItem())

            val outOfRange = """{"accent":"violet","reader":{"fontSize":99,"margin":-5,"justify":"yes"}}"""
            store.hydrateFromRemote(json(outOfRange))

            val hydrated = awaitItem()
            assertEquals(AccentId.VIOLET, hydrated.accent)
            assertEquals(ThemeMode.SYSTEM, hydrated.themeMode)
            assertEquals(ReaderPreferences.FONT_SIZE_RANGE.endInclusive.toInt(), hydrated.reader.fontSize)
            assertEquals(ReaderPreferences.MARGIN_RANGE.start.toInt(), hydrated.reader.margin)
            assertEquals(ReaderPreferences.DEFAULT.justify, hydrated.reader.justify)
        }
    }

    @Test
    fun anUnsentChangeOnTheDeviceWinsOverTheAccount() = runTest {
        val store = newStore()
        store.setAccent(AccentId.VIOLET)

        store.hydrateFromRemote(json("""{"accent":"azure"}"""))
        assertEquals(AccentId.VIOLET, store.state.value.accent)

        passTheDebounce()
        store.hydrateFromRemote(json("""{"accent":"azure"}"""))
        assertEquals(AccentId.AZURE, store.state.value.accent)
    }

    @Test
    fun aRefusedSendKeepsTheDeviceChoiceFirstAndTheNextChangeSendsItAgain() = runTest {
        failSends = true

        val store = newStore()
        store.setAccent(AccentId.VIOLET)
        passTheDebounce()

        store.hydrateFromRemote(json("""{"accent":"azure"}"""))
        assertEquals(AccentId.VIOLET, store.state.value.accent)

        failSends = false
        store.setThemeMode(ThemeMode.DARK)
        passTheDebounce()
        assertEquals("violet", sent.single().text("accent"))
    }

    @Test
    fun aFontTheAppCannotRenderIsSentBackUntilTheUserPicksOne() = runTest {
        val store = newStore()
        store.hydrateFromRemote(json("""{"reader":{"fontId":"$UNSUPPORTED_FONT"}}"""))
        assertEquals(ReaderFont.SANS, store.state.value.reader.font)

        store.setAccent(AccentId.AMBER)
        passTheDebounce()
        assertEquals(UNSUPPORTED_FONT, sent.last().reader().text("fontId"))

        store.updateReader { it.copy(font = ReaderFont.MONO) }
        passTheDebounce()
        assertEquals("mono", sent.last().reader().text("fontId"))
    }

    @Test
    fun endingTheSessionDropsThePendingSendAndLetsTheNextAccountApply() = runTest {
        val store = newStore()
        store.setAccent(AccentId.VIOLET)

        store.onSessionEnded()
        passTheDebounce()
        store.hydrateFromRemote(json("""{"accent":"azure"}"""))

        assertTrue(sent.isEmpty())
        assertEquals(AccentId.AZURE, store.state.value.accent)
    }

    @Test
    fun theDevicePreferencesSurviveANewLaunch() = runTest {
        val store = newStore()
        store.setThemeMode(ThemeMode.DARK)
        store.updateReader { it.copy(fontSize = CUSTOM_FONT_SIZE, theme = ReaderTheme.SEPIA) }

        val relaunched = newStore()

        assertEquals(store.state.value, relaunched.state.value)
        assertEquals(CUSTOM_FONT_SIZE, relaunched.state.value.reader.fontSize)
    }

    @Test
    fun resettingTheReaderKeepsTheThemeOfTheApp() = runTest {
        val store = newStore()
        store.setThemeMode(ThemeMode.LIGHT)
        store.updateReader { it.copy(fontSize = CUSTOM_FONT_SIZE) }

        store.resetReader()

        assertEquals(ThemeMode.LIGHT, store.state.value.themeMode)
        assertEquals(ReaderPreferences.DEFAULT, store.state.value.reader)
    }

    @Test
    fun appThemesRoundTripAcrossAccountSyncAndDeviceRestart() = runTest {
        val store = newStore()
        store.hydrateFromRemote(json("""{"accent":"amber","reader":{"widthId":"wide"}}"""))
        assertEquals(AppThemeChoice(), store.state.value.themeChoice)

        store.setTheme(AppTheme.CATPPUCCIN)
        store.setTheme(pureBlack = true)
        passTheDebounce()

        val saved = sent.single()
        assertEquals("catppuccin", saved.text("appTheme"))
        assertEquals("true", saved.text("pureBlack"))
        assertEquals("wide", saved.reader().text("widthId"))
        assertEquals("amber", saved.text("accent"))

        val expected = AppThemeChoice(AppTheme.CATPPUCCIN, pureBlack = true)
        assertEquals(expected, newStore().state.value.themeChoice)

        val nextDevice = PreferencesStore(InMemorySharedPreferences(), backgroundScope) { ApiResult.Success(Unit) }
        nextDevice.hydrateFromRemote(saved)
        assertEquals(expected, nextDevice.state.value.themeChoice)
    }

    @Test
    fun switchingAccountsCancelsThePreviousReadersPendingTheme() = runTest {
        val store = newStore()
        store.hydrateAccount(1L, json("""{"appTheme":"nord","pureBlack":true}"""))
        store.hydrateAccount(1L, json("""{"accent":"amber"}"""))
        assertEquals(AppThemeChoice(AppTheme.NORD, true), store.state.value.themeChoice)

        store.setTheme(AppTheme.CATPPUCCIN)
        store.hydrateAccount(2L, null)
        passTheDebounce()
        assertEquals(emptyList<JsonObject>(), sent)
        assertEquals(AppThemeChoice(), store.state.value.themeChoice)
    }

    @Test
    fun unknownServerThemesSurviveUnrelatedEditsUntilReplaced() = runTest {
        val store = newStore()
        store.hydrateFromRemote(json("""{"appTheme":"future-palette","pureBlack":true}"""))
        assertEquals(AppThemeChoice(AppTheme.DEFAULT, true), store.state.value.themeChoice)
        store.setAccent(AccentId.AZURE)
        passTheDebounce()
        assertEquals("future-palette", sent.last().text("appTheme"))

        store.setTheme(AppTheme.DEFAULT)
        passTheDebounce()
        assertEquals(AppTheme.DEFAULT.id, sent.last().text("appTheme"))
    }

    private fun TestScope.newStore() = PreferencesStore(storage, backgroundScope) { payload ->
        if (failSends) {
            ApiResult.Error(code = null, message = "offline")
        } else {
            sent += payload
            ApiResult.Success(Unit)
        }
    }

    // The sync runs in the background scope, which advanceUntilIdle leaves alone.
    private fun TestScope.passTheDebounce() {
        advanceTimeBy(DEBOUNCE_MILLISECONDS)
        runCurrent()
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun JsonObject.text(key: String): String? = getValue(key).jsonPrimitive.content

    private fun JsonObject.reader(): JsonObject = getValue("reader").jsonObject
}
