package com.novelrealm.mobile.core.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import java.util.Collections

/** A driver that records the SQL of every query and every statement it runs, so a test can count re-queries. */
class CountingDriver(private val delegate: SqlDriver) : SqlDriver by delegate {

    private val queried = Collections.synchronizedList(mutableListOf<String>())
    private val executed = Collections.synchronizedList(mutableListOf<String>())

    /** How many queries ran whose SQL contains [fragment]. */
    fun queriesOf(fragment: String): Int = synchronized(queried) { queried.count { fragment in it } }

    /** How many statements ran whose SQL contains [fragment]. */
    fun statementsOf(fragment: String): Int = synchronized(executed) { executed.count { fragment in it } }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        queried += sql

        return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        executed += sql

        return delegate.execute(identifier, sql, parameters, binders)
    }
}
