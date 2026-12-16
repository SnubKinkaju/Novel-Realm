package com.novelrealm.mobile.core.database.driver

/** Runs each read of a subscribed query: the database handler's runner holds its profile's database open through it. */
interface QueryRunner {
    suspend fun <R> run(read: suspend () -> R): R
}
