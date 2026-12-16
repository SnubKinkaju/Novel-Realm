package com.novelrealm.mobile.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.profile.DeviceIdentity
import com.novelrealm.mobile.core.database.profile.ProfileDatabase
import com.novelrealm.mobile.core.database.profile.ProfileKey
import java.io.File
import java.nio.file.Files
import java.util.Properties
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * A profile database in memory on the JDBC driver, opened as the app opens one, with the handler the repositories
 * take. Its queries run on the caller's thread, so a test sees each write's effect at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseFixture private constructor(val driver: CountingDriver, val mirrorFolder: File) {

    private val signals = AtomicInteger()

    val profiles = ProfileDatabase(
        opener = { driver.also { opened -> Database.Schema.create(opened).await() } },
        identity = DeviceIdentity(mirrorFolder),
        io = UnconfinedTestDispatcher(),
    )

    val handler = DatabaseHandler(profiles, UnconfinedTestDispatcher()) { signals.incrementAndGet() }

    val database: Database get() = checkNotNull(profiles.session.value).database

    /** How many committed writes told the sync they left rows to push. */
    val dirtySignals: Int get() = signals.get()

    companion object {
        suspend fun open(profile: ProfileKey = ProfileKey.Account(1)): DatabaseFixture {
            // A Robolectric test of the same JVM may have registered the driver of its own class loader alone
            Class.forName("org.sqlite.JDBC")

            val properties = Properties().apply { put("foreign_keys", "true") }

            // Under Robolectric each sandbox loads the driver anew, which registers it with DriverManager only once
            // its class is initialized: done here, before the first connection of the sandbox looks for it.
            Class.forName("org.sqlite.JDBC")

            val driver = CountingDriver(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties))
            val fixture = DatabaseFixture(driver, Files.createTempDirectory("devices").toFile())

            fixture.profiles.open(profile)

            return fixture
        }
    }
}
