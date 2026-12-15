package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.SheetChapterRequest
import com.novelrealm.client.model.SheetReportRequest
import com.novelrealm.client.model.SheetReportResponse
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.jsonPrimitive

/** The limits of `POST /api/sheets`, which a longer sheet or field would break: the report keeps within them. */
internal object SheetLimits {
    const val CHAPTERS_PER_CALL = 2_000
    const val CHAPTERS_PER_EDITION = 20_000
    const val TITLE = 255
    const val AUTHOR = 255
    const val COVER = 255
    const val DESCRIPTION = 10_000
    const val GENRES = 30
    const val GENRE = 100
    const val CHAPTER_NAME = 1_000
    const val NUMBER_SCALE = 2
    val NUMBER_MAX = BigDecimal("99999999.99")
}

private const val SECURE_SCHEME = "https://"
private const val SCHEME_RELATIVE = "//"

/**
 * The reports of [this] sheet: the chapters in reading order, oldest first as the server numbers them, in calls of at
 * most [SheetLimits.CHAPTERS_PER_CALL]; every call carries the fields of the novel, so that any of them can go alone.
 * The addresses go as the source gives them, which the server reduces to the path on the site's host and refuses on
 * another host.
 */
internal fun SourceSheet.requests(): List<SheetReportRequest> {
    val chapters = chapters.asReversed().take(SheetLimits.CHAPTERS_PER_EDITION).map(SChapter::request)
    val slices = chapters.chunked(SheetLimits.CHAPTERS_PER_CALL).ifEmpty { listOf(emptyList()) }

    return slices.map { slice -> novel.request(siteKey, language, slice) }
}

private fun SNovel.request(siteKey: String, language: String, chapters: List<SheetChapterRequest>) =
    SheetReportRequest(
        address = url,
        chapters = chapters,
        language = language,
        source = siteKey,
        title = title.take(SheetLimits.TITLE),
        author = author?.takeIf { it.isNotBlank() }?.take(SheetLimits.AUTHOR),
        coverUrl = thumbnailUrl?.let(::secureCover),
        description = description?.takeIf { it.isNotBlank() }?.take(SheetLimits.DESCRIPTION),
        genres = genres.map { it.trim().take(SheetLimits.GENRE) }.filter { it.isNotEmpty() }.distinct()
            .take(SheetLimits.GENRES).ifEmpty { null },
        status = status.reported(),
    )

private fun SChapter.request() = SheetChapterRequest(
    address = url,
    name = name.takeIf { it.isNotBlank() }?.take(SheetLimits.CHAPTER_NAME),
    number = chapterNumber.takeIf { it >= 0 }?.let { BigDecimal(it.toString()).setScale(SheetLimits.NUMBER_SCALE,
        RoundingMode.HALF_UP) }?.takeIf { it <= SheetLimits.NUMBER_MAX },
    publishedAt = dateUpload.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).toString() },
)

/** The server keeps a cover only at an https address of at most [SheetLimits.COVER] characters. */
private fun secureCover(url: String): String? {
    val secure = if (url.startsWith(SCHEME_RELATIVE)) "https:$url" else url

    return secure.takeIf { it.startsWith(SECURE_SCHEME, ignoreCase = true) && it.length <= SheetLimits.COVER }
        ?.takeIf { it.none(Char::isWhitespace) }
}

/** The statuses the server knows; the others leave its field as it is. */
private fun SNovel.Status.reported(): NovelStatus? = when (this) {
    SNovel.Status.ONGOING -> NovelStatus.ONGOING
    SNovel.Status.COMPLETED, SNovel.Status.PUBLISHING_FINISHED -> NovelStatus.COMPLETED
    else -> null
}

/**
 * The work and the edition of the reports of one sheet, with the id and the number of each of its chapters by address;
 * the first call is the one that creates the work.
 */
internal fun List<SheetReportResponse>.reportedSheet(): ReportedSheet {
    val last = last()
    val chapters = flatMap { it.chapters }

    return ReportedSheet(last.novelId, last.editionId, chapters.associate { it.address to it.id },
        chapters.associate { it.address to it.chapterNumber }, first().created)
}

/**
 * A decimal of the API, such as the number of a chapter, as a JSON number written and read digit for digit: the
 * generated client leaves its serializer to the app.
 */
object DecimalNumberSerializer : KSerializer<BigDecimal> {

    override val descriptor = PrimitiveSerialDescriptor("DecimalNumber", PrimitiveKind.DOUBLE)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: BigDecimal) {
        val plain = value.toPlainString()

        if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonUnquotedLiteral(plain))
        else encoder.encodeString(plain)
    }

    override fun deserialize(decoder: Decoder): BigDecimal =
        if (decoder is JsonDecoder) BigDecimal(decoder.decodeJsonElement().jsonPrimitive.content)
        else BigDecimal(decoder.decodeString())
}
