package com.novelrealm.module.catalog.edition;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * An edition of a work: the novel as one source publishes it.
 *
 * @param novelId       the work it is an edition of
 * @param source        the key of the source, such as {@code chikari}; {@code legacy} for a novel stored before the
 *                      catalogue had a source
 * @param address       the address of the novel at its source
 * @param language      the language it is written in, such as {@code en}
 * @param chapterCount  the chapters the source announced, null until known
 * @param lastCheckedAt when its chapters were last checked at the source, null until then
 */
public record EditionResponse(
        Long id,
        Long novelId,
        String source,
        String address,
        String language,
        @Nullable Integer chapterCount,
        @Nullable Instant lastCheckedAt) {

    static EditionResponse from(EditionEntity edition) {
        return new EditionResponse(
                edition.getId(),
                edition.getNovelId(),
                edition.getSource(),
                edition.getAddress(),
                edition.getLanguage(),
                edition.getFreshness().chapterCount(),
                edition.getLastCheckedAt());
    }
}
