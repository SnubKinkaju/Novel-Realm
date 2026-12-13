package com.novelrealm.module.passage.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/** The server extracts the quote from chapter text. UTF-16 offsets are block-local and the end is exclusive. */
record CreateQuoteRequest(
        @NotNull(message = "{BLOCK_REQUIRED}")
        @Min(value = 0, message = "{BLOCK_INDEX_INVALID}")
        Integer blockIndex,

        @NotNull(message = "{SELECTION_START_REQUIRED}")
        @Min(value = 0, message = "{SELECTION_START_INVALID}")
        Integer startOffset,

        @NotNull(message = "{SELECTION_END_REQUIRED}")
        @Min(value = 0, message = "{SELECTION_END_INVALID}")
        Integer endOffset,

        @Min(value = 0, message = "{BLOCK_INDEX_INVALID}")
        @Nullable Integer endBlockIndex
) {}
