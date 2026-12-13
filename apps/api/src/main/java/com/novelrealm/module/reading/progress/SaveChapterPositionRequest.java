package com.novelrealm.module.reading.progress;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Where the reader stopped in a chapter, in percent of its length. */
record SaveChapterPositionRequest(
        @NotNull(message = "{FIELD_REQUIRED}")
        @Min(value = 0, message = "{VALUE_TOO_SMALL}")
        @Max(value = SaveChapterPositionRequest.END_OF_CHAPTER, message = "{VALUE_TOO_LARGE}")
        Integer percent
) {
    /** The position of a chapter read to its end, which marks it read. */
    static final int END_OF_CHAPTER = 100;
}
