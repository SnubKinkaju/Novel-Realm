package com.novelrealm.module.library.filing;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.library.entry.ReadingStatus;
import com.novelrealm.module.library.membership.SelectionValidator;

public record LibraryItemResponse(NovelResponse novel, ReadingStatus status, Instant addedAt, List<Long> categoryIds,
                                  String membershipVersion, long totalChapters, long readChapters) {
    public static LibraryItemResponse of(NovelResponse novel, ReadingStatus status, Instant added, List<Long> shelves,
                                         long total, long read) {
        List<Object> identity = new ArrayList<>();
        identity.add(novel.id());
        identity.add(added);
        identity.addAll(shelves);

        return new LibraryItemResponse(novel, status, added, shelves, SelectionValidator.fingerprint(identity), total, read);
    }
}
