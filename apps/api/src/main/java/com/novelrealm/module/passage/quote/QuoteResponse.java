package com.novelrealm.module.passage.quote;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.quotecard.QuoteCardResponse;

/**
 * A quote of the collection, with the text frozen when it was captured. The state of its anchor is not here: checking
 * it reads the whole text of the chapter, so it is asked for one quote at a time, when the reader goes back to it.
 * {@code publishedPostId} is the publication of the quote on the profile of its reader, null while it is private;
 * {@code card} the card its reader designed, null while they designed none; {@code novelAuthor} signs the card;
 * {@code spoiler} says its reader marked it as a spoiler, which veils its publication as the spoiler gate says.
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
        Instant createdAt,
        @Nullable Long publishedPostId,
        @Nullable QuoteCardResponse card,
        @Nullable String novelAuthor,
        boolean spoiler
) {
    static QuoteResponse from(PassageAnnotationEntity quote, ChapterResponse chapter, NovelResponse novel) {
        return from(quote, new QuotePlace(chapter, novel), null, null);
    }

    static QuoteResponse from(PassageAnnotationEntity quote, QuotePlace place, @Nullable Long publishedPostId,
            @Nullable QuoteCardResponse card) {
        ChapterResponse chapter = place.chapter();
        NovelResponse novel = place.novel();

        return new QuoteResponse(
                quote.getId(),
                quote.getQuotedText(),
                novel.id(),
                novel.title(),
                novel.coverImageUrl(),
                chapter.id(),
                chapter.chapterNumber(),
                chapter.title(),
                quote.getCreatedAt(),
                publishedPostId,
                card,
                novel.author(),
                quote.isSpoiler());
    }

    /** The chapter of a quote and its novel. */
    record QuotePlace(ChapterResponse chapter, NovelResponse novel) {}
}
