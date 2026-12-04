package com.novelrealm.module.library.entry;

import java.time.Instant;

import com.novelrealm.module.catalog.novel.NovelResponse;

/** A novel of the library, with the reader's own status and the time they added it. */
public record LibraryEntryResponse(
        NovelResponse novel,
        ReadingStatus status,
        Instant addedAt
) {}
