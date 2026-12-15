package com.novelrealm.module.catalog.novel;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The sheet of a novel as the app of a member read it on a source. The server stores no alternative title.
 *
 * @param author      blank when the source names no author
 * @param description blank when the source gives none
 * @param coverUrl    an https address, null when the source has no cover
 * @param status      null when the source does not say
 * @param genres      the names of its genres, as the source writes them
 */
public record ReportedNovelRequest(
        String title,
        String author,
        String description,
        @Nullable String coverUrl,
        @Nullable NovelStatus status,
        List<String> genres) {
}
