// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/DatabaseBindings.kt (providesSqlDriver).
// Modified for Novel Realm: one file per profile, named by the caller, in a folder of its own that the backup rules
// leave out; the migration flag kept on the opener rather than on a repository.
package com.novelrealm.mobile.core.database.driver

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConcurrencyModel.MultipleReadersSingleWriter
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConfiguration
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConnectionFactory
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDriver
import com.novelrealm.mobile.core.database.Database
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The folder of the profile databases under `databases/`, which the backup rules exclude whole. */
const val PROFILE_DATABASE_FOLDER = "profiles"

private const val BUSY_TIMEOUT_MILLIS = 3000

// What Android's own SQLite sets on every connection (SQLiteGlobal.getJournalSizeLimit), which Mihon's database runs
// on: without it, the WAL keeps on disk whatever size a burst of writes grew it to, hundreds of megabytes after a
// first pull or a large seed, since SQLite reuses the file from its start rather than truncating it.
private const val JOURNAL_SIZE_LIMIT_BYTES = 524_288
private const val WAL_READERS = 4
private const val LOW_RAM_WAL_READERS = 1

/**
 * Opens a profile database with the bundled SQLite: WAL on every device, so a write never blocks reads, one writer and
 * four readers, one reader on a low-RAM device since each connection keeps its own page cache.
 */
class AndroidDatabaseOpener(private val context: Context) : DatabaseOpener {

    private val migrating = MutableStateFlow(false)

    /** Whether the schema of the database being opened is older than this build's: a migration runs. */
    val isMigrating: StateFlow<Boolean> = migrating.asStateFlow()

    override suspend fun open(fileName: String): SqlDriver {
        val folder = context.getDatabasePath(PROFILE_DATABASE_FOLDER).apply { mkdirs() }
        val isLowRam = context.getSystemService<ActivityManager>()?.isLowRamDevice == true

        return AndroidxSqliteDriver(
            connectionFactory = BundledConnections,
            databaseType = AndroidxSqliteDatabaseType.File(File(folder, fileName).path),
            schema = Database.Schema,
            configuration = AndroidxSqliteConfiguration(
                isForeignKeyConstraintsEnabled = true,
                concurrencyModel = MultipleReadersSingleWriter(
                    isWal = true,
                    walCount = if (isLowRam) LOW_RAM_WAL_READERS else WAL_READERS,
                ),
            ),
            // Runs before the driver compares the schema version, and onOpen once the schema is ready
            onConfigure = {
                val version = executePragmaQuery("user_version", { QueryResult.Value(it.apply { next() }.getLong(0)) })

                migrating.value = version in 1..<Database.Schema.version
            },
            onOpen = { migrating.value = false },
        )
    }
}

private object BundledConnections : AndroidxSqliteConnectionFactory {
    override val driver: SQLiteDriver = BundledSQLiteDriver()

    override fun createConnection(name: String): SQLiteConnection =
        driver.open(name).apply {
            execSQL("PRAGMA busy_timeout = $BUSY_TIMEOUT_MILLIS")
            execSQL("PRAGMA journal_size_limit = $JOURNAL_SIZE_LIMIT_BYTES")
        }
}
