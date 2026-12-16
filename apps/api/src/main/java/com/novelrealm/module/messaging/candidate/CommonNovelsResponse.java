package com.novelrealm.module.messaging.candidate;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.NovelRefResponse;

/** The novels the viewer has in their library that a member reads in public, the first {@code novels} of {@code count}. */
public record CommonNovelsResponse(long count, List<CommonNovel> novels) {

    static final CommonNovelsResponse NONE = new CommonNovelsResponse(0, List.of());

    /** {@code novelRef} locates the default edition of the novel at its source. */
    public record CommonNovel(long id, String title, @Nullable String coverUrl, @Nullable NovelRefResponse novelRef) {}
}
