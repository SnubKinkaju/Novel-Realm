package com.novelrealm.module.messaging.share;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.ChapterRefResponse;
import com.novelrealm.module.catalog.locator.LocatorProjection;
import com.novelrealm.module.catalog.locator.NovelRefResponse;

/**
 * {@code spoiler} says the quote shared is marked as a spoiler, which the clients still veil with one tap once open.
 * {@code novelRef} locates the edition of the chapter shared, or the work's default one, at its source; {@code chapterRef}
 * the chapter, null while it is veiled or when it has no address there.
 */
public record MessageShareResponse(long novelId, String novelTitle, @Nullable String coverUrl, @Nullable Long chapterId,
        @Nullable Integer chapterNumber, @Nullable Long quoteId, @Nullable Integer blockIndex, @Nullable String quoteText,
        boolean spoilerHidden, boolean spoiler, @Nullable NovelRefResponse novelRef,
        @Nullable ChapterRefResponse chapterRef) {

    public MessageShareResponse concealed() {
        return new MessageShareResponse(novelId, novelTitle, null, null, chapterNumber, null, null, null, true, spoiler,
                novelRef, null);
    }

    public MessageShareResponse located(LocatorProjection locators) {
        return new MessageShareResponse(novelId, novelTitle, coverUrl, chapterId, chapterNumber, quoteId, blockIndex, quoteText,
                spoilerHidden, spoiler, locators.novel(novelId, chapterId), locators.chapter(chapterId));
    }

    MessageShareResponse marked(boolean marked) {
        return new MessageShareResponse(novelId, novelTitle, coverUrl, chapterId, chapterNumber, quoteId, blockIndex, quoteText,
                spoilerHidden, marked, novelRef, chapterRef);
    }
}
