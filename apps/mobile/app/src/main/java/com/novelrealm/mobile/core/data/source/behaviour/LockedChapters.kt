package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.novel.SChapter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.jsoup.nodes.Element

/** The key of the memo of a chapter its site locks, so that reading it fails at once as locked. */
private const val LOCKED = "locked"

/**
 * The chapters a site sells or keeps for its members, `chapters.locked` in a theme or site file. A row whose link
 * starts with one of [linkStartsWith], `#` until the chapter is bought, has no address and is always left out; a row
 * matching [rowSelector] is left out or kept marked locked, as [mode] says.
 */
@Serializable
data class LockedChapterRule(
    val rowSelector: String? = null,
    val mode: LockedMode = LockedMode.HIDE,
    val linkStartsWith: List<String> = listOf("#", "javascript:"),
) {
    /** Whether [href], the link of a row, leads nowhere until the chapter is bought. */
    fun hasNoAddress(href: String): Boolean = href.trim().let { link -> linkStartsWith.any(link::startsWith) }

    /** Whether [row] is one of a locked chapter. */
    fun locks(row: Element): Boolean = rowSelector?.let(row::`is`) == true
}

@Serializable
enum class LockedMode {
    /** The chapter is left out of the list, as keiyoushi does. */
    @SerialName("hide")
    HIDE,

    /** The chapter stays in the list, and reading it fails as locked without a request. */
    @SerialName("mark")
    MARK,
}

/** This chapter, marked locked: reading it fails with a locked chapter. */
fun SChapter.markedLocked(): SChapter = copy(memo = JsonObject(memo + (LOCKED to JsonPrimitive(true))))

/** Whether this chapter was listed as locked by its site. */
val SChapter.isLocked: Boolean get() = (memo[LOCKED] as? JsonPrimitive)?.booleanOrNull == true
