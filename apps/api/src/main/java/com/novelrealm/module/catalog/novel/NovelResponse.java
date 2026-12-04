package com.novelrealm.module.catalog.novel;

import java.time.Instant;

public record NovelResponse(
        Long id,
        String title,
        String author,
        String description,
        String coverImageUrl,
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
