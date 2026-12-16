// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/QueryExtension.kt.
// Modified for Novel Realm: each run of the query goes through a runner, which holds the profile's database open.
package com.novelrealm.mobile.core.database.driver

import app.cash.sqldelight.Query
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

fun <T : Any> Query<T>.subscribeToList(
    runner: QueryRunner,
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<List<T>> = asFlow().pausedWhileUnsubscribed().map { withContext(context) { runner.run { it.awaitAsList() } } }

fun <T : Any> Query<T>.subscribeToOne(
    runner: QueryRunner,
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<T> = asFlow().pausedWhileUnsubscribed().map { withContext(context) { runner.run { it.awaitAsOne() } } }

fun <T : Any> Query<T>.subscribeToOneOrNull(
    runner: QueryRunner,
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<T?> = asFlow().pausedWhileUnsubscribed().map { withContext(context) { runner.run { it.awaitAsOneOrNull() } } }
