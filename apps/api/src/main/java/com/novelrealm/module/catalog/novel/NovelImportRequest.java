package com.novelrealm.module.catalog.novel;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;

/**
 * A novel as a source describes it.
 *
 * @param source     the key of the source, such as {@code chikari}
 * @param sourceId   the stable id of the novel at the source, {@link #NO_SOURCE_ID} when the source gave none
 * @param sourceSlug the slug of the novel at the source
 * @param address    the address of the novel at the source, as the app's extension of the source names its page,
 *                   which keys the edition of the source
 * @param author     blank when the source does not name one
 * @param coverUrl   null when the source has no cover
 * @param genres     the names of its genres
 */
public record NovelImportRequest(
        String source,
        long sourceId,
        String sourceSlug,
        String address,
        String title,
        String author,
        String description,
        @Nullable String coverUrl,
        NovelStatus status,
        boolean nsfw,
        List<String> genres,
        SourceFreshnessProjection freshness) {

    public static final long NO_SOURCE_ID = 0;

    public boolean hasSourceId() {
        return sourceId != NO_SOURCE_ID;
    }
}
