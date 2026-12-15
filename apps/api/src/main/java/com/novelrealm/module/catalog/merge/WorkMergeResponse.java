package com.novelrealm.module.catalog.merge;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * A merge of two works, as its log keeps it.
 *
 * @param absorbedTitle the title of the absorbed work, whose row is gone
 * @param mergedBy      the administrator who merged them, null once their account is deleted
 */
public record WorkMergeResponse(Long keptNovelId, Long absorbedNovelId, String absorbedTitle,
        @Nullable Long mergedBy, Instant mergedAt) {

    static WorkMergeResponse from(WorkMergeEntity merge) {
        return new WorkMergeResponse(merge.getKeptNovelId(), merge.getAbsorbedNovelId(), merge.getAbsorbedTitle(),
                merge.getMergedBy(), merge.getMergedAt());
    }
}
