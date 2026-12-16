package com.novelrealm.module.catalog.locator;

import org.jspecify.annotations.Nullable;

/**
 * Where a work is read: its default edition, or the edition a payload names, at its source.
 *
 * @param novelId   the work, as reviews, showcases and posts name it
 * @param editionId the edition at {@code source}
 * @param source    the family key of the source, such as {@code archiveofourown} for every language it publishes in
 * @param address   the address of the novel at the source, relative to its site
 * @param language  the language the edition is written in, a BCP 47 tag such as {@code en}
 * @param cover     the cover of the work, an https address on a host of the source, null when it has none
 */
public record NovelRefResponse(
        long novelId, long editionId, String source, String address, String language, String title,
        @Nullable String cover) {}
