package com.novelrealm.module.reading.progress;

import java.io.Serializable;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/** The key of {@link ChapterProgressEntity}: its fields bear the names of the entity's {@code @Id} attributes. */
class ChapterProgressId implements Serializable {

    private static final long serialVersionUID = 1L;

    private @Nullable Long userId;
    private @Nullable Long chapterId;

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof ChapterProgressId that)) {
            return false;
        }

        return Objects.equals(userId, that.userId) && Objects.equals(chapterId, that.chapterId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, chapterId);
    }
}
