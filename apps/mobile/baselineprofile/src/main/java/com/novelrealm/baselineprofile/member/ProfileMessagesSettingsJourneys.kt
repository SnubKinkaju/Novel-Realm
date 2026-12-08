package com.novelrealm.baselineprofile.member

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.OpeningSection
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.frameMetric
import com.novelrealm.baselineprofile.journey.openingMetrics
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The frames of every screen of the member's own space: the profile and its form, the notifications, the messages and
 * the settings. Each journey goes there as a member does, waits for the content that proves the screen drew, scrolls
 * it when it scrolls, exercises its main interaction and comes back, so that a screen failing to show fails its
 * journey. None writes to the server or changes a setting: nothing is sent, saved, followed or deleted, and a choice
 * dialog closes unchanged. A screen that loads a lot has its opening measured apart from its scrolling. The opening
 * of the profile is NavigationBenchmark's.
 */
class ProfileMessagesSettingsJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun scrollProfile() = journey(setup = {
        device.awaitOwnProfile()
        device.revealProfileTabs()
    }) { device.flingThrough("the profile", mayLeave = true) }

    @Test
    fun profileTabs() = journey(setup = {
        device.awaitOwnProfile()
        device.revealProfileTabs()
    }) { device.browseProfileTabs() }

    @Test
    fun editProfile() = journey(setup = { device.awaitOwnProfile() }) {
        device.openEditProfile()
        device.flingThrough("the form of the profile")
        device.closeEditProfile()
    }

    @Test
    fun openNotifications() = journey(setup = {}) {
        device.openNotifications()
        device.closeNotifications()
    }

    @Test
    fun scrollNotifications() = journey(setup = { device.openNotifications() }) {
        device.flingThrough("the notifications")
    }

    @Test
    fun filterNotifications() = journey(setup = { device.openNotifications() }) { device.filterNotifications() }

    @Test
    fun openMailbox() = journey(setup = { device.openFeed() }, openingMetrics(OpeningSection.Mailbox)) {
        device.openMailbox()
        device.closeMailbox()
    }

    @Test
    fun scrollMailbox() = journey(setup = { inMailbox() }) { device.flingThrough("the conversations") }

    @Test
    fun mailboxFolders() = journey(setup = { inMailbox() }) { device.browseMailboxFolders() }

    @Test
    fun openConversation() = journey(setup = { inMailbox() }) {
        device.openConversation()
        device.closeConversation()
    }

    @Test
    fun scrollConversation() = journey(setup = { inConversation() }) { device.scrollConversation() }

    @Test
    fun conversationComposer() = journey(setup = { inConversation() }) { device.focusComposer() }

    @Test
    fun newMessage() = journey(setup = { inMailbox() }, openingMetrics(OpeningSection.NewMessage)) {
        device.searchRecipient()
    }

    @Test
    fun messageSettings() = journey(setup = { inMailbox() }) { device.browseMessageSettings() }

    @Test
    fun openSettings() = journey(setup = { device.awaitOwnProfile() }, openingMetrics(OpeningSection.Settings)) {
        device.openSettings()
        device.flingThrough("the settings")
        device.closeSettings()
    }

    @Test
    fun searchSettings() = journey(setup = { inSettings() }) {
        device.searchSettings()
        device.closeSettingsPage(SETTINGS_TITLE)
    }

    @Test
    fun accountSettings() = settingsPage(SettingsPage.Account)

    @Test
    fun appearanceSettings() = settingsPage(SettingsPage.Appearance)

    @Test
    fun downloadSettings() = settingsPage(SettingsPage.Downloads)

    @Test
    fun notificationSettings() = settingsPage(SettingsPage.Notifications)

    @Test
    fun storageSettings() = settingsPage(SettingsPage.Storage)

    @Test
    fun privacySettings() = settingsPage(SettingsPage.Privacy)

    @Test
    fun blockedMembers() = settingsPage(SettingsPage.BlockedMembers, SettingsPage.Privacy)

    @Test
    fun advancedSettings() = settingsPage(SettingsPage.Advanced)

    @Test
    fun aboutSettings() = settingsPage(SettingsPage.About)

    @Test
    fun licenses() = settingsPage(SettingsPage.Licenses, SettingsPage.About)

    @Test
    fun licenseText() = settingsPage(SettingsPage.LicenseText, SettingsPage.About, SettingsPage.Licenses)

    private fun MacrobenchmarkScope.inMailbox() {
        device.openFeed()
        device.openMailbox()
    }

    private fun MacrobenchmarkScope.inConversation() {
        inMailbox()
        device.openConversation()
    }

    private fun MacrobenchmarkScope.inSettings() {
        device.awaitOwnProfile()
        device.openSettings()
    }

    /**
     * Opens [page] from the last of [parents], each opened from the one before, the first from the list of the
     * settings; browses it and comes back.
     */
    private fun settingsPage(page: SettingsPage, vararg parents: SettingsPage) = journey(setup = {
        inSettings()
        parents.forEach(device::openSettingsPage)
    }) {
        device.openSettingsPage(page)
        device.browseSettingsPage(page)
        device.closeSettingsPage(parents.lastOrNull()?.content ?: SETTINGS_TITLE)
    }

    /**
     * One journey from a new process on the library: [setup] leads to the screen, [measure] is measured, its frames
     * or the [metrics] of an opening.
     */
    private fun journey(
        setup: MacrobenchmarkScope.() -> Unit,
        metrics: List<Metric> = listOf(frameMetric()),
        measure: MacrobenchmarkScope.() -> Unit,
    ) = benchmark.measureRepeated(
        iterations = ITERATIONS,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            device.awaitLibrary()
            setup()
        },
        metrics = metrics,
        measureBlock = measure,
    )
}
