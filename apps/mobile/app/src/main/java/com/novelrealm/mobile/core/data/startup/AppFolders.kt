package com.novelrealm.mobile.core.data.startup

import android.content.Context
import java.io.File

/**
 * The folders of the app, asked of Android once. Each getter of a Context checks on the disk that its folder exists, at
 * every call: [StartupReads] asks them off the main thread as the app starts, and the graphs build their files from
 * these, so that a screen that builds one never reads the disk.
 */
class AppFolders(private val context: Context) {

    val files: File by lazy { context.filesDir }

    val cache: File by lazy { context.cacheDir }

    val noBackup: File by lazy { context.noBackupFilesDir }

    fun resolve() {
        files
        cache
        noBackup
    }
}
