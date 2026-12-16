package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.ChapterRefResponse
import com.novelrealm.client.model.NovelRefResponse

// The generated models have no default values: these fill what a test does not look at.

/** The book of the server's novel [id], at an edition of its own number, on Royal Road. */
fun novelRefResponse(id: Long, title: String = "Roman $id", cover: String? = null) = NovelRefResponse(
    address = "/fiction/$id",
    cover = cover,
    editionId = id,
    language = "en",
    novelId = id,
    source = "royalroad",
    title = title,
)

/** The locator of the server's chapter [id], the [ordinal]-th of its edition, at its address on Royal Road. */
fun chapterRefResponse(id: Long, ordinal: Int, title: String = "Chapter $ordinal") = ChapterRefResponse(
    address = "/fiction/chapter/$id",
    chapterId = id,
    number = ordinal.toBigDecimal(),
    ordinal = ordinal,
    title = title,
)
