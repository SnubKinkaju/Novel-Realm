package com.novelrealm.module.library.membership;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;

public final class SelectionValidator {
    private SelectionValidator() {}

    public static List<Long> ids(List<Long> ids) {
        if (ids == null || ids.stream().anyMatch(id -> id == null || id < 1)
                || new HashSet<>(ids).size() != ids.size()) {
            throw ShelfException.invalid();
        }

        return ids;
    }

    public static void version(String current, @Nullable String expected) {
        if (!current.equals(expected)) {
            throw new ApiException(Platform.STALE_SELECTION);
        }
    }

    /** Length prefixes distinguish names containing any of the separator characters. */
    public static String fingerprint(Collection<?> fields) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            for (Object field : fields) {
                byte[] bytes = field.toString().getBytes(StandardCharsets.UTF_8);
                digest.update((bytes.length + ":").getBytes(StandardCharsets.US_ASCII));
                digest.update(bytes);
            }

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
