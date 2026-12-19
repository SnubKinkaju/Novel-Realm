package com.novelrealm.mobile.core.data.inbox

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.session.SessionStore

class InboxUnreadStore(private val storage: SharedPreferences,
    private val account: () -> String?) {
    constructor(context: Context, session: SessionStore) :
        this(context.getSharedPreferences("inbox_unread", Context.MODE_PRIVATE), {
            session.userId()?.let { "id-$it" } ?: session.pseudo.value?.let { "pseudo-$it" }
        })

    data class Snapshot(val owner: String?, val ids: Set<String>)

    fun forget(id: Long) = storage.edit { remove("id-$id") }

    @Synchronized
    fun snapshot(): Snapshot {
        val owner = account()

        return Snapshot(owner, owner?.let { storage.getStringSet(it, emptySet()) }.orEmpty().toSet())
    }

    @Synchronized
    fun change(snapshot: Snapshot, add: Set<String> = emptySet(), remove: Set<String> = emptySet()) {
        val owner = snapshot.owner ?: return

        if (add.isEmpty() && remove.isEmpty()) return

        val ids = storage.getStringSet(owner, emptySet()).orEmpty() - remove + add

        storage.edit { if (ids.isEmpty()) remove(owner) else putStringSet(owner, ids) }
    }
}
