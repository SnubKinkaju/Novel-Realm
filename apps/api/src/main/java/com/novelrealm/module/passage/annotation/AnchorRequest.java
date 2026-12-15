package com.novelrealm.module.passage.annotation;

import java.util.Optional;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

/**
 * The paragraph a reaction, a comment or a quote hangs on, as the app names it: the index it displays and, from an app
 * that computes them, the hashes of the paragraph, of the one before it and of the one after it. An app that sends no
 * hash leaves them to the server, which computes them from the text of the chapter. The first paragraph has no
 * {@code prevHash} and the last no {@code nextHash}.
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

    /** The paragraph at this index, its hashes left to the server. */
    public static AnchorRequest unhashed(int blockIndex) {
        return new AnchorRequest(blockIndex, null, null, null);
    }

    /** The anchor as the app wrote it, empty when it sent no hash. */
    public Optional<Anchor> sentAnchor(Long chapterId) {
        return textHash == null
                ? Optional.empty()
                : Optional.of(new Anchor(chapterId, blockIndex, textHash, prevHash, nextHash));
    }

    private static boolean wellFormed(@Nullable String hash) {
        return hash == null || HASH.matcher(hash).matches();
    }
}
