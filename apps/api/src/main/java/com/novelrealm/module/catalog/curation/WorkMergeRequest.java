package com.novelrealm.module.catalog.curation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Two works that are one: the kept work takes the editions and what the members hold of the absorbed work, whose id
 * leads to the kept work from then on.
 */
record WorkMergeRequest(
        @NotNull(message = "{FIELD_REQUIRED}") @Positive(message = "{INVALID_ID}") Long keptNovelId,
        @NotNull(message = "{FIELD_REQUIRED}") @Positive(message = "{INVALID_ID}") Long absorbedNovelId) {}
