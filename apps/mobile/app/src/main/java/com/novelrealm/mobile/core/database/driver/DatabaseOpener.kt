package com.novelrealm.mobile.core.database.driver

import app.cash.sqldelight.db.SqlDriver

/** Opens the database file named [fileName], creating it with the schema when it does not exist yet. */
fun interface DatabaseOpener {
    suspend fun open(fileName: String): SqlDriver
}
