package com.novelrealm.module.ingestion.source;

import java.math.BigDecimal;

/**
 * A source of novels. What a provider's protocol and JSON look like stays in its adapter; the ingestion knows these
 * records alone. Every method throws {@link SourceUnavailableException} when the source cannot be reached after its
 * retries, and when the novel or chapter asked for does not exist.
 */
public interface SourcePort {

    /** The short key of the source, stored in {@code novels.source}, such as {@code chikari}. */
    String sourceKey();

    /**
     * A page of the catalogue of the source.
     *
     * @param sort the order of the source, such as {@code added}; null for its default order
     */
    SourcePageResponse<SourceNovelResponse> listCatalog(String sort, int offset, int limit);

    /** The detail of a novel: its description, genres and freshness. */
    SourceNovelResponse fetchNovel(String slug);

    SourcePageResponse<SourceChapterEntryResponse> listChapters(String slug, int offset, int limit);

    SourceChapterResponse fetchChapter(String slug, BigDecimal number);
}
