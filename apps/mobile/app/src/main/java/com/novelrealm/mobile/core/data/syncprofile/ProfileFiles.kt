package com.novelrealm.mobile.core.data.syncprofile

import com.novelrealm.mobile.core.database.profile.ProfileKey
import java.io.File

/** The companions SQLite keeps beside a database in WAL mode, which move and go with it. */
private val COMPANIONS = listOf("-wal", "-shm", "-journal")

/** The files of the profile databases, in the folder the opener creates them in. */
class ProfileFiles(private val folder: File) {

    fun exists(profile: ProfileKey): Boolean = File(folder, profile.fileName).isFile

    /** Gives the database of [from] to [to], whose file does not exist; both are closed. */
    fun rename(from: ProfileKey, to: ProfileKey) {
        val target = File(folder, to.fileName)

        check(!target.exists()) { "The profile ${to.name} already has a database" }

        File(folder, from.fileName).renameTo(target)
        COMPANIONS.forEach { suffix ->
            File(folder, from.fileName + suffix).takeIf(File::exists)?.renameTo(File(folder, to.fileName + suffix))
        }
    }

    /** Deletes the database of [profile], closed, and its companions. */
    fun delete(profile: ProfileKey) {
        File(folder, profile.fileName).delete()
        COMPANIONS.forEach { File(folder, profile.fileName + it).delete() }
    }
}
