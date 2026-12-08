package com.novelrealm.module.social.feed;

import java.util.List;

import org.jspecify.annotations.Nullable;

/** A page of one member's publications, of the kinds asked for, or of every kind when none is. */
record MemberPostsRequest(@Nullable List<SocialPostKind> kind, @Nullable String cursor, int limit) {

    List<String> kinds() {
        var chosen = kind == null || kind.isEmpty() ? List.of(SocialPostKind.values()) : kind;

        return chosen.stream().map(Enum::name).distinct().toList();
    }
}
