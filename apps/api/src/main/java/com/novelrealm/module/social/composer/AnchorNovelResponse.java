package com.novelrealm.module.social.composer;

import org.jspecify.annotations.Nullable;

/** A novel a post may hang on, with the furthest chapter the member read, which is the furthest they may name. */
public record AnchorNovelResponse(long novelId, String title, @Nullable String author, @Nullable String coverImageUrl,
        @Nullable Long chapterId, @Nullable Integer chapterNumber) {}
