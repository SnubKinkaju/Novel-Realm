package com.novelrealm.platform.web;

import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public record CursorPageResponse<T>(List<T> items, @Nullable String nextCursor) {

    public static int limit(int requested) {
        if (requested < 1 || requested > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choisissez entre 1 et 50 résultats.");
        }

        return requested;
    }

    public static long before(@Nullable String cursor) {
        if (cursor == null) {
            return Long.MAX_VALUE;
        }

        try {
            long id = Long.parseLong(cursor);

            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // A malformed cursor is refused below, as an out-of-range one.
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Curseur invalide.");
    }

    /** The cursor of a page read by rank rather than by id: the number of rows before it. */
    public static int offset(@Nullable String cursor) {
        if (cursor == null) {
            return 0;
        }

        try {
            int offset = Integer.parseInt(cursor);

            if (offset >= 0) {
                return offset;
            }
        } catch (NumberFormatException ignored) {
            // A malformed cursor is refused below, as an out-of-range one.
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Curseur invalide.");
    }

    /** {@code rows} holds one row past the page when another page follows. */
    public static <T> CursorPageResponse<T> fromOffset(List<T> rows, int limit, int offset) {
        int count = Math.min(rows.size(), limit);

        return new CursorPageResponse<>(List.copyOf(rows.subList(0, count)), rows.size() > count ? Integer.toString(offset + limit) : null);
    }

    public static <R, T> CursorPageResponse<T> from(List<R> rows, int limit, Function<R, T> item, Function<R, String> cursor) {
        int count = Math.min(rows.size(), limit);
        List<T> items = rows.subList(0, count).stream().map(item).toList();

        return new CursorPageResponse<>(items, rows.size() > count ? cursor.apply(rows.get(count - 1)) : null);
    }
}
