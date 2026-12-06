package com.novelrealm.mobile.core.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.UUID

/**
 * Must stay equal to the file the backup rules exclude, in `res/xml/backup_rules.xml` and
 * `data_extraction_rules.xml`.
 */
private const val FILE_NAME = "novelrealm_installation"
private const val KEY_ID = "installation_id"

/**
 * A random id drawn once per installation of the app, so that the server tells the devices of one account apart: the
 * stream a device opens replaces the one it opened before. It outlives the sessions, and stays out of the backups, or a
 * phone restored from another would share its id.
 */
class InstallationStore internal constructor(openStorage: () -> SharedPreferences) {

    constructor(context: Context) : this({ context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) })

    private val storage: SharedPreferences by lazy(openStorage)

    @Synchronized
    fun id(): String = storage.getString(KEY_ID, null)
        ?: UUID.randomUUID().toString().also { drawn -> storage.edit { putString(KEY_ID, drawn) } }
}
