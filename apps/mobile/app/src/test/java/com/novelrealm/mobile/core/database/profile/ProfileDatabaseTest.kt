package com.novelrealm.mobile.core.database.profile

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.novelrealm.mobile.core.database.Database
import com.novelrealm.mobile.core.database.driver.DatabaseOpener
import java.nio.file.Files
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileDatabaseTest {

    private val opened = mutableListOf<String>()
    private val logs = mutableListOf<String>()

    private val opener = DatabaseOpener { fileName ->
        opened += fileName
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { Database.Schema.create(it).await() }
    }

    private val profiles = ProfileDatabase(
        opener = opener,
        identity = DeviceIdentity(Files.createTempDirectory("devices").toFile()),
        io = UnconfinedTestDispatcher(),
        log = { logs += it },
    )

    @Test
    fun eachProfileHasItsOwnFile() = runTest {
        profiles.open(ProfileKey.Local)
        profiles.open(ProfileKey.Account(42))

        assertEquals(listOf("reading-local.db", "reading-42.db"), opened)
    }

    @Test
    fun anotherProfileOpensUnderANewGenerationAndRetiresTheFormer() = runTest {
        val local = profiles.open(ProfileKey.Local)
        val account = profiles.open(ProfileKey.Account(42))

        assertNotEquals(local.generation, account.generation)
        assertFalse(profiles.isCurrent(local.generation))
        assertTrue(profiles.isCurrent(account.generation))
        assertSame(account, profiles.current())
    }

    @Test
    fun openingTheProfileAlreadyOpenKeepsIt() = runTest {
        val first = profiles.open(ProfileKey.Account(42))

        assertSame(first, profiles.open(ProfileKey.Account(42)))
        assertEquals(1, opened.size)
    }

    @Test
    fun theDatabaseNamesItsProfile() = runTest {
        val meta = profiles.open(ProfileKey.Account(42)).database.metaQueries

        assertEquals(MetaKeys.KIND_ACCOUNT, meta.getValue(MetaKeys.PROFILE_KIND).awaitAsOne())
        assertEquals("42", meta.getValue(MetaKeys.ACCOUNT_ID).awaitAsOne())
    }

    @Test
    fun theOpenIsLoggedWithItsDuration() = runTest {
        profiles.open(ProfileKey.Local)

        assertTrue(logs.single().matches(Regex("Opened reading-local.db in \\d+ ms")))
    }
}
