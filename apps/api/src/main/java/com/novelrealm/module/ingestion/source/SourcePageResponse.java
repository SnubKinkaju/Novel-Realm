package com.novelrealm.module.ingestion.source;

import java.util.List;

/**
 * A page of what the source lists: novels of its catalogue, or chapters of a novel without their text.
 *
 * @param total the number of items the source holds in the whole list
 */
public record SourcePageResponse<T>(List<T> items, int total, int offset, int limit) {

    public boolean hasMore() {
        return offset + items.size() < total;
    }
}
