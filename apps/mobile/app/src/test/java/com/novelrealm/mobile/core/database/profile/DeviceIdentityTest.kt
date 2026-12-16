package com.novelrealm.mobile.core.database.profile

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.novelrealm.mobile.core.database.Database
import com.novelrealm.mobile.core.database.driver.databaseOf
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val PROFILE = ProfileKey.Account(42)

class DeviceIdentityTest {

    private val folder: File = Files.createTempDirectory("devices").toFile()
    private val identity = DeviceIdentity(folder)

    private suspend fun database(): Database {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

        Database.Schema.create(driver).await()

        return databaseOf(driver)
    }

    @Test
    fun theIdStaysWhileTheDatabaseAndItsCopyAgree() = runTest {
        val database = database()

        assertEquals(identity.ensure(database, PROFILE), identity.ensure(database, PROFILE))
    }

    @Test
    fun aRestoredDatabaseTakesANewIdAndDropsTheBatchItWasSending() = runTest {
        val database = database()
        val former = identity.ensure(database, PROFILE)

        database.metaQueries.setValue(MetaKeys.INFLIGHT_BATCH, "{}")
        File(folder, "42.device").delete()

        val fresh = identity.ensure(database, PROFILE)

        assertNotEquals(former, fresh)
        assertNull(database.metaQueries.getValue(MetaKeys.INFLIGHT_BATCH).awaitAsOneOrNull())
        assertEquals(fresh, database.metaQueries.getValue(MetaKeys.DEVICE_ID).awaitAsOneOrNull())
    }

    @Test
    fun aCopyOfAnotherDeviceDoesNotLendItsId() = runTest {
        val database = database()
        val former = identity.ensure(database, PROFILE)

        File(folder, "42.device").writeText("another-device")

        assertNotEquals(former, identity.ensure(database, PROFILE))
    }
}
