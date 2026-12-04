package com.novelrealm.module.passage.quote;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;

/**
 * A quote of the collection, with the text frozen when it was captured. The state of its anchor is not here: checking
 * it reads the whole text of the chapter, so it is asked for one quote at a time, when the reader goes back to it.
 */
record QuoteResponse(
        Long id,
        String quotedText,
        Long novelId,
        String novelTitle,
        @Nullable String novelCoverUrl,
        Long chapterId,
        int chapterNumber,
        String chapterTitle,
        Instant createdAt
) {
    static QuoteResponse from(PassageAnnotationEntity quote, ChapterResponse chapter, NovelResponse novel) {
        return new QuoteResponse(
                quote.getId(),
                quote.getQuotedText(),
                novel.id(),
                novel.title(),
                novel.coverImageUrl(),
                chapter.id(),
                chapter.chapterNumber(),
                chapter.title(),
                quote.getCreatedAt());
    }
}
