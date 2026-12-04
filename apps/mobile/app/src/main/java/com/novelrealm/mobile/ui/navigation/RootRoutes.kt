package com.novelrealm.mobile.ui.navigation

/**
 * The routes of the root navigation: the tab shell, and the screens stacked full screen over it. The `block` and
 * `comments` arguments of the reader are optional: `block` at 0 or more opens a passage, `comments` scrolls to the
 * discussion at the end of the chapter.
 */
object RootRoutes {
    const val MAIN = "main"

    const val ARGUMENT_USER = "userId"
    const val ARGUMENT_NOVEL = "novelId"
    const val ARGUMENT_CHAPTER = "chapterId"
    const val ARGUMENT_BLOCK = "block"
    const val ARGUMENT_COMMENTS = "comments"

    const val NO_BLOCK = -1

    const val USER = "user/{$ARGUMENT_USER}"
    const val NOVEL = "novel/{$ARGUMENT_NOVEL}"
    const val REVIEWS = "novel/{$ARGUMENT_NOVEL}/reviews"
    const val READER = "reader/{$ARGUMENT_NOVEL}/{$ARGUMENT_CHAPTER}" +
        "?$ARGUMENT_BLOCK={$ARGUMENT_BLOCK}&$ARGUMENT_COMMENTS={$ARGUMENT_COMMENTS}"

    fun user(userId: Long) = "user/$userId"

    fun novel(novelId: Long) = "novel/$novelId"

    fun reviews(novelId: Long) = "novel/$novelId/reviews"

    fun reader(novelId: Long, chapterId: Long) = "reader/$novelId/$chapterId"

    fun readerAt(novelId: Long, chapterId: Long, block: Int, comments: Boolean = false) =
        "${reader(novelId, chapterId)}?$ARGUMENT_BLOCK=$block&$ARGUMENT_COMMENTS=$comments"
}
