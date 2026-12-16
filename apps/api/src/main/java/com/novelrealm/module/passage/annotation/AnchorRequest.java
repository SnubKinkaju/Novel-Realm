package com.novelrealm.module.passage.annotation;

import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

/**
 * The paragraph a reaction, a comment or a quote hangs on, as the app names it: the index it displays and the hashes of
 * the paragraph, of the one before it and of the one after it, computed on the text the member reads. The first
 * paragraph has no {@code prevHash} and the last no {@code nextHash}.
 */
public record AnchorRequest(
        int blockIndex,
        @Nullable String textHash,
        @Nullable String prevHash,
        @Nullable String nextHash
) {

    /** The shape of a hash: the first 16 hexadecimal characters of a SHA-256, in lowercase. */
    public static final String HASH_PATTERN = "^[0-9a-f]{16}$";

    private static final Pattern HASH = Pattern.compile(HASH_PATTERN);

    /** @throws ApiException when a hash has another shape, or a neighbour comes without the hash of the paragraph */
    public AnchorRequest {
        boolean neighbourAlone = textHash == null && (prevHash != null || nextHash != null);

        if (neighbourAlone || !wellFormed(textHash) || !wellFormed(prevHash) || !wellFormed(nextHash)) {
            throw new ApiException(PassageErrorKind.ANCHOR_INVALID);
        }
    }

    /**
     * The anchor as the app wrote it on this chapter.
     *
     * @throws ApiException {@code PASSAGE_NOT_IN_CHAPTER} when it sent no hash: the server has no text to find the
     *         paragraph in from its index alone
     */
    public Anchor anchorIn(Long chapterId) {
        if (textHash == null) {
            throw new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
        }

        return new Anchor(chapterId, blockIndex, textHash, prevHash, nextHash);
    }

    private static boolean wellFormed(@Nullable String hash) {
        return hash == null || HASH.matcher(hash).matches();
    }
}
