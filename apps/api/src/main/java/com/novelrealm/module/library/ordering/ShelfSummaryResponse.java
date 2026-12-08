package com.novelrealm.module.library.ordering;

import java.util.List;

public record ShelfSummaryResponse(String shelfVersion, List<ShelfRowResponse> categories, long allCount,
                                  long uncategorizedCount, long unreadChapters) {
    public record ShelfRowResponse(long id, String name, int position, long count) {}
}
