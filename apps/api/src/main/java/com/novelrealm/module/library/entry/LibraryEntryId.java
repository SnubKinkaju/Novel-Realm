package com.novelrealm.module.library.entry;

import java.io.Serializable;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/** The key of {@link LibraryEntryEntity}: its fields bear the names of the entity's {@code @Id} attributes. */
class LibraryEntryId implements Serializable {

    private static final long serialVersionUID = 1L;

    private @Nullable Long userId;
    private @Nullable Long novelId;

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof LibraryEntryId that)) {
            return false;
        }

        return Objects.equals(userId, that.userId) && Objects.equals(novelId, that.novelId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, novelId);
    }
}
