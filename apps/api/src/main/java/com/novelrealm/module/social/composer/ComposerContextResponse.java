package com.novelrealm.module.social.composer;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.ChapterRefResponse;
import com.novelrealm.module.catalog.locator.LocatorProjection;
import com.novelrealm.module.catalog.locator.NovelRefResponse;

/**
 * What the composer needs when it opens: whether the community rules were accepted, whether an image may be attached
 * now, and up to three suggestions drawn from the member's reading, offered as invitations, never published alone.
 * {@code novelRef} locates each suggestion's book at its source, at the edition of its chapter when it names one, and
 * {@code chapterRef} that chapter, null for a chapter without an address there.
 */
public record ComposerContextResponse(boolean termsAccepted, boolean imagesAllowed, @Nullable SuggestedChapter chapter,
        @Nullable SuggestedQuote quote, @Nullable SuggestedNovel finished) {

    /** The last chapter read in the last 48 hours. */
    public record SuggestedChapter(long novelId, String novelTitle, @Nullable String coverImageUrl, long chapterId,
            int chapterNumber, @Nullable NovelRefResponse novelRef, @Nullable ChapterRefResponse chapterRef) {

        SuggestedChapter located(LocatorProjection locators) {
            return new SuggestedChapter(novelId, novelTitle, coverImageUrl, chapterId, chapterNumber,
                    locators.novel(novelId, chapterId), locators.chapter(chapterId));
        }
    }

    /** The newest quote of the last 7 days that no post carries, with what a card needs to print it. */
    public record SuggestedQuote(long quoteId, long novelId, String novelTitle, @Nullable String coverImageUrl,
            long chapterId, int chapterNumber, String chapterTitle, String quotedText,
            @Nullable NovelRefResponse novelRef, @Nullable ChapterRefResponse chapterRef) {

        SuggestedQuote located(LocatorProjection locators) {
            return new SuggestedQuote(quoteId, novelId, novelTitle, coverImageUrl, chapterId, chapterNumber, chapterTitle,
                    quotedText, locators.novel(novelId, chapterId), locators.chapter(chapterId));
        }
    }

    /** A completed novel whose last chapter was read in the last 7 days. */
    public record SuggestedNovel(long novelId, String novelTitle, @Nullable String coverImageUrl,
            @Nullable NovelRefResponse novelRef) {

        SuggestedNovel located(LocatorProjection locators) {
            return new SuggestedNovel(novelId, novelTitle, coverImageUrl, locators.novel(novelId));
        }
    }
}
