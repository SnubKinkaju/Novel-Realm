// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/source/StubSourceRepositoryImpl.kt and
// domain/src/main/java/tachiyomi/domain/source/model/StubSource.kt.
// Modified for Novel Realm: the key and the family of each site beside its id, the whole index stored at each load
// rather than one source at a time, and a stub made from a key alone when a pull names a site the index has not given.
package com.novelrealm.mobile.core.data.sourcedb

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.database.Source
import com.novelrealm.mobile.core.database.profile.DatabaseHandler

/** A site the profile knows: [installed] is false for a stub, whose novels open in the "not installed" state. */
data class StoredSource(
    val id: Long,
    val key: String,
    val family: String,
    val name: String,
    val language: String,
    val installed: Boolean,
)

class SourceRepository(private val handler: DatabaseHandler) {

    suspend fun getAll(): List<StoredSource> = handler.await {
        sourceQueries.findAll().awaitAsList().map { it.toStoredSource() }
    }

    suspend fun getSource(id: Long): StoredSource? = handler.await {
        sourceQueries.findOne(id).awaitAsOneOrNull()?.toStoredSource()
    }

    suspend fun getSourceByKey(key: String): StoredSource? = handler.await {
        sourceQueries.findByKey(key).awaitAsOneOrNull()?.toStoredSource()
    }

    /** The source a novel of [sourceId] is stored under: that of its family, which a language variant shares. */
    suspend fun familySourceId(sourceId: Long): Long =
        getSource(sourceId)?.let { HttpSource.generateId(it.family) } ?: sourceId

    /**
     * Stores every site of [catalog], completing the stubs a pull made, and turns the sites it no longer lists into
     * stubs. An empty catalog, before the first index loads, changes nothing.
     */
    suspend fun storeCatalog(catalog: ExtensionCatalog) {
        if (catalog.sites.isEmpty()) return

        handler.write {
            val queries = database.sourceQueries

            catalog.sites.forEach { site ->
                queries.upsert(
                    id = HttpSource.generateId(site.key),
                    key = site.key,
                    family = catalog.familyOf(site.key),
                    name = site.name,
                    language = site.language,
                )
            }

            queries.markUninstalled(catalog.sites.map { it.key })
        }
    }

    /** The source of [key], a stub until the index lists it. */
    suspend fun ensureSource(key: String): Long {
        val id = HttpSource.generateId(key)

        handler.write { database.sourceQueries.insertStub(id, key) }

        return id
    }
}

private fun Source.toStoredSource(): StoredSource = StoredSource(id, key, family, name, language, installed)
