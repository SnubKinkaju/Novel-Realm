package com.novelrealm.module.library.entry;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.jspecify.annotations.Nullable;

/**
 * A novel to add to the library; without a status, it starts as {@link ReadingStatus#PLAN_TO_READ}.
 *
 * @param editionId the edition of the novel the member reads, such as the one of the sheet the app just reported;
 *                  without it, the first edition of the novel
 */
public record AddLibraryEntryRequest(
        @NotNull(message = "{FIELD_REQUIRED}")
        Long novelId,

        @Nullable ReadingStatus status,

        @Nullable @Positive Long editionId
) {}
