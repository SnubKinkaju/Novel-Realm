package com.novelrealm.module.passage.quote;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService.BlockResolution;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;

/**
 * Where a quote stands in the current text of its chapter: {@code alive} and {@code blockIndex} are resolved on that
 * text, {@code blockIndex} being -1 once the passage is gone. The anchor as stored comes with them, for an app that
 * places the quote on its own blocks: the hash of its first block and those of the blocks before and after it (absent
 * at the ends of the chapter and on quotes kept before the anchors kept them), the number of blocks it covers, and for
 * a quote of several blocks the hash of the range, made of the hashes of its blocks put end to end.
 */
public record QuoteAnchorResponse(
        boolean alive,
        int blockIndex,
        Long chapterId,
        Long novelId,
        String textHash,
        @Nullable String prevHash,
        @Nullable String nextHash,
        int blockCount,
        @Nullable String rangeHash
) {
    static QuoteAnchorResponse of(BlockResolution resolution, ChapterResponse chapter, PassageAnnotationEntity quote) {
        Anchor anchor = quote.anchor();
        QuoteSpan span = quote.getQuoteSpan();
        int blockCount = span == null ? 1 : span.endBlockIndex() - anchor.blockIndex() + 1;

        return new QuoteAnchorResponse(resolution.alive(), resolution.blockIndex(), chapter.id(), chapter.novelId(),
                anchor.textHash(), anchor.prevHash(), anchor.nextHash(), blockCount, span == null ? null : span.hash());
    }
}
