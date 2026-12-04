package com.novelrealm.module.reading.progress;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Where the reader stopped in a chapter, in percent of its length. */
record SaveChapterPositionRequest(
        @NotNull(message = "Le pourcentage est obligatoire")
        @Min(value = 0, message = "Le pourcentage doit être ≥ 0")
        @Max(value = SaveChapterPositionRequest.END_OF_CHAPTER, message = "Le pourcentage doit être ≤ 100")
        Integer percent
) {
    /** The position of a chapter read to its end, which marks it read. */
    static final int END_OF_CHAPTER = 100;
}
