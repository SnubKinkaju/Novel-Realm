package com.novelrealm.module.catalog.novel;

import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;

/**
 * A stored novel of a source.
 *
 * @param slug      the slug the source knows it by
 * @param freshness what the source announced at the last sync
 */
public record SourcedNovelResponse(Long id, String slug, SourceFreshnessProjection freshness) {

    static SourcedNovelResponse from(NovelEntity novel) {
        String slug = novel.getSourceSlug() != null ? novel.getSourceSlug() : novel.getSlug();

        return new SourcedNovelResponse(novel.getId(), slug, novel.getFreshness());
    }
}
