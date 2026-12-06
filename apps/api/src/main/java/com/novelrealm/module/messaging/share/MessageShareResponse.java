package com.novelrealm.module.messaging.share;

import org.jspecify.annotations.Nullable;

/** {@code spoiler} says the quote shared is marked as a spoiler, which the clients still veil with one tap once open. */
public record MessageShareResponse(long novelId, String novelTitle, @Nullable String coverUrl, @Nullable Long chapterId,
        @Nullable Integer chapterNumber, @Nullable Long quoteId, @Nullable Integer blockIndex, @Nullable String quoteText,
        boolean spoilerHidden, boolean spoiler) {

    public MessageShareResponse concealed() {
        return new MessageShareResponse(novelId, novelTitle, null, null, chapterNumber, null, null, null, true, spoiler);
    }

    MessageShareResponse marked(boolean marked) {
        return new MessageShareResponse(novelId, novelTitle, coverUrl, chapterId, chapterNumber, quoteId, blockIndex, quoteText,
                spoilerHidden, marked);
    }
}
