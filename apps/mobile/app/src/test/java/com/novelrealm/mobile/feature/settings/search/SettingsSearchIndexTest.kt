package com.novelrealm.mobile.feature.settings.search

import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.preferencescreen.preferenceKey
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page
import com.novelrealm.mobile.feature.settings.hub.settingsDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchIndexTest {
    private val appearance = SettingsSection(Page.Appearance, "Apparence", listOf(
        Preference.Group("Thème", listOf(
            Preference.Custom("Mode du thème", "Système, clair, sombre") {},
            Preference.Switch("Noir pur", false, {}, visible = false),
        )),
        Preference.Group("Affichage", listOf(Preference.Choice("Format de date", 1, mapOf(1 to "05/12/2026"), {}))),
    ))

    private val reader = SettingsSection(Page.Reader, "Lecteur", listOf(
        Preference.Group("Écran", listOf(Preference.Switch("Garder l’écran allumé", true, {}),
            Preference.Switch("Télécharger uniquement en Wi-Fi", true, {}))),
        Preference.Info("Les marges s’appliquent à tous les romans"),
        Preference.Text("Rétablir les réglages par défaut", PreferenceOptions("Marges, police et fond")),
    ))

    private val index = settingsIndex(listOf(appearance, reader))

    @Test
    fun aRowIsFoundByWordsOfItsTitleOrSubtitleInAnyOrderWithoutCaseOrAccents() {
        assertEquals(listOf("Mode du thème"), index.search("  SOMBRE theme ").map { it.title })
        assertEquals(listOf("Garder l’écran allumé"), index.search("l'ecran ALLUME").map { it.title })
        assertEquals(listOf("Format de date"), index.search("05/12").map { it.title })
        assertEquals(listOf("Télécharger uniquement en Wi-Fi"), index.search("wifi").map { it.title })
    }

    @Test
    fun aResultLeadsToItsScreenUnderTheBreadcrumbsOfItsGroup() {
        val found = index.search("garder").single()

        assertEquals(Page.Reader, found.page)
        assertEquals("Lecteur > Écran", found.breadcrumbs)
        assertEquals(preferenceKey("Écran", "Garder l’écran allumé"), found.key)
        assertEquals("Lecteur", index.search("retablir").single().breadcrumbs)
    }

    @Test
    fun aGroupHeaderIsFoundAndLeadsToItsScreen() {
        val found = index.search("affichage").single()

        assertEquals("Affichage", found.title)
        assertEquals("Apparence", found.breadcrumbs)
    }

    @Test
    fun hiddenRowsNotesAndBlankQueriesFindNothing() {
        assertTrue(index.search("noir pur").isEmpty())
        assertTrue(index.search("marges s’appliquent").isEmpty())
        assertTrue(index.search("   ").isEmpty())
        assertTrue(index.search("inexistant").isEmpty())
    }

    @Test
    fun theSearchKeepsTheOrderOfTheScreensAndStopsAtTenResults() {
        val many = SettingsSection(Page.Library, "Bibliothèque",
            (1..12).map { Preference.Text("Étagère $it") })
        val results = settingsIndex(listOf(appearance, many)).search("etagere")

        assertEquals(10, results.size)
        assertEquals("Étagère 1", results.first().title)
        assertEquals(listOf(Page.Appearance, Page.Library), settingsIndex(listOf(appearance, many))
            .search("e").map { it.page }.distinct())
    }

    @Test
    fun theDirectoryListsEveryCategoryOnceInMihonsOrderWithASummary() {
        assertEquals(listOf("Apparence", "Bibliothèque", "Lecteur", "Téléchargements", "Compte", "Notifications",
            "Données et stockage", "Sécurité et confidentialité", "Avancé", "À propos"),
            settingsDirectory.map { it.label })
        assertEquals(Page.entries, settingsDirectory.map { it.page })
        assertTrue(settingsDirectory.all { it.subtitle.isNotBlank() })
    }
}
