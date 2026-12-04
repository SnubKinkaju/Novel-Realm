package com.novelrealm.module.catalog.novel;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record NovelResponse(
        Long id,
        String title,
        String author,
        String description,
        @Nullable String coverImageUrl,
        NovelStatus status,
        Instant createdAt) {

    static NovelResponse from(NovelEntity novel) {
        return new NovelResponse(
                novel.getId(),
                novel.getTitle(),
                novel.getAuthor(),
                novel.getDescription(),
                novel.getCoverUrl(),
                novel.getStatus(),
                novel.getCreatedAt());
    }
}
