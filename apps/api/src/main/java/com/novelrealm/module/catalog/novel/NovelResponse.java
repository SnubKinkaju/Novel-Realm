package com.novelrealm.module.catalog.novel;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record NovelResponse(
        Long id,
        String title,
        String author,
        @Nullable String coverImageUrl,
        Instant createdAt) {

    static NovelResponse from(NovelEntity novel) {
        return new NovelResponse(
                novel.getId(),
                novel.getTitle(),
                novel.getAuthor(),
                novel.getCoverUrl(),
                novel.getCreatedAt());
    }
}
