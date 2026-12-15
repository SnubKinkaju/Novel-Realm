package com.novelrealm.module.library.migration;

import java.time.Instant;

import com.novelrealm.module.library.entry.ReadingStatus;

/**
 * The library entry after a move: the work and the edition it follows now, its status, and when it joined the library,
 * the date of the old entry unless the member kept that one.
 */
record LibraryEditionMoveResponse(Long novelId, Long editionId, ReadingStatus status, Instant addedAt) {}
