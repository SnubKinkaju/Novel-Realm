package com.novelrealm.mobile.core.data.composer

import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * A draft of one account on this device: the one being written, kept silently between two openings of the composer,
 * or the one the outbox sends, in another [slot]; and whether the spoiler hint was shown. A draft is written whole,
 * through a temporary file, so a crash never leaves half of one.
 */
class PostDraftStore(private val root: File, private val account: () -> String?, private val slot: String) {
    private val json = Json { ignoreUnknownKeys = true }

    /** The account signed in now, whose slot the calls that name none use. */
    fun owner(): String? = account()

    fun load(): PostDraft? = load(account())

    /** The draft in the slot of [owner], who may have signed out since: the outbox keeps a post with its author. */
    fun load(owner: String?): PostDraft? = synchronized(this) {
        val file = file(owner) ?: return null

        try {
            if (file.exists()) json.decodeFromString<PostDraft>(file.readText()) else null
        } catch (_: SerializationException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    /** Keeps [draft], or forgets the kept one and its images when nothing worth keeping is left. */
    fun save(draft: PostDraft) = save(draft, account())

    fun save(draft: PostDraft, owner: String?) {
        if (draft.isEmpty) {
            discard(load(owner), owner)
        } else {
            synchronized(this) { file(owner)?.let { write(it, draft) } }
        }
    }

    /** True once [draft] replaced what [file] held, through a temporary file so that a crash never leaves half. */
    private fun write(file: File, draft: PostDraft): Boolean = try {
        file.parentFile?.mkdirs()

        val temporary = File(file.path + ".tmp")
        temporary.writeText(json.encodeToString(PostDraft.serializer(), draft))
        temporary.renameTo(file)
    } catch (_: IOException) {
        false
    }

    /** Forgets the draft; its images go with it unless [keepImages], when the outbox still needs them. */
    fun discard(draft: PostDraft? = load(), keepImages: Boolean = false) = discard(draft, account(), keepImages)

    fun discard(draft: PostDraft?, owner: String?, keepImages: Boolean = false) {
        synchronized(this) { file(owner)?.delete() }

        if (!keepImages) draft?.images?.forEach { File(it.path).delete() }
    }

    var hinted: Boolean
        get() = flag().exists()
        set(value) {
            if (value) flag().apply { parentFile?.mkdirs() }.createNewFile() else flag().delete()
        }

    private fun flag() = File(root, "spoiler-hint")

    private fun file(owner: String?): File? = owner?.let { File(root, "$slot-${it.hashCode().toUInt()}.json") }
}
