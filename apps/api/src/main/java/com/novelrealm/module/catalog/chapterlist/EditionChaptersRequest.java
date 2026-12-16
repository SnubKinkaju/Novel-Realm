package com.novelrealm.module.catalog.chapterlist;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** The editions whose chapters the app reads, each past the last chapter it holds of it. */
public record EditionChaptersRequest(
        @NotNull @Size(min = 1, max = 200) List<@NotNull @Valid EditionAfterRequest> editions) {

    /**
     * An edition, read past one of its chapters.
     *
     * @param afterChapterId the highest server id of a chapter of the edition the app holds, null to read the whole
     *                       list
     */
    public record EditionAfterRequest(@Positive long editionId, @Nullable @Min(0) Long afterChapterId) {}
}
