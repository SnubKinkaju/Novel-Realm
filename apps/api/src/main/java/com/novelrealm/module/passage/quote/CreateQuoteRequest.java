package com.novelrealm.module.passage.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.passage.annotation.AnchorRequest;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;

/**
 * A selection the reader keeps: from {@code startOffset} in block {@code blockIndex} to {@code endOffset} in block
 * {@code endBlockIndex}, or in the same block when it is absent. UTF-16 offsets are block-local and the end is
 * exclusive. An app that hashes its blocks also sends the text it selected, the hashes of the first block and of its
 * neighbours, the hash of the last block and the hash of the range, made of the hashes of its blocks
 * ({@code endTextHash} and {@code rangeHash} for a selection over several blocks only). While the server holds the
 * text of the chapter, it cuts the quote there itself and checks what the app sent against it.
 */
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
        @Nullable Integer endBlockIndex,

        @Size(max = PassageAnnotationEntity.MAX_QUOTED_LENGTH, message = "{QUOTE_TOO_LONG}")
        @Nullable String text,

        @Pattern(regexp = AnchorRequest.HASH_PATTERN, message = "{ANCHOR_INVALID}")
        @Nullable String textHash,

        @Pattern(regexp = AnchorRequest.HASH_PATTERN, message = "{ANCHOR_INVALID}")
        @Nullable String prevHash,

        @Pattern(regexp = AnchorRequest.HASH_PATTERN, message = "{ANCHOR_INVALID}")
        @Nullable String nextHash,

        @Pattern(regexp = AnchorRequest.HASH_PATTERN, message = "{ANCHOR_INVALID}")
        @Nullable String endTextHash,

        @Pattern(regexp = AnchorRequest.HASH_PATTERN, message = "{ANCHOR_INVALID}")
        @Nullable String rangeHash
) {
    AnchorRequest anchor() {
        return new AnchorRequest(blockIndex, textHash, prevHash, nextHash);
    }

    /** The last block of the selection, the first one when it holds a single block. */
    int lastBlockIndex() {
        return endBlockIndex == null ? blockIndex : endBlockIndex;
    }
}
