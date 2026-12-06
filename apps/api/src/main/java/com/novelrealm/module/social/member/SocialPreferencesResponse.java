package com.novelrealm.module.social.member;

import java.util.List;

import org.jspecify.annotations.Nullable;

/** {@code spoilers} is how far the spoiler gate goes for this member as a viewer. */
public record SocialPreferencesResponse(boolean privateProfile, boolean shareLibrary, List<Long> sharedShelfIds,
        List<Long> showcaseNovelIds, boolean showComments, boolean showStats, @Nullable String accent,
        @Nullable Long pinnedPostId, SpoilerMode spoilers) {

    /**
     * « Selon ma lecture » veils what lies beyond the viewer's reading of a novel they started; « Toujours » also the
     * novels not started; « Jamais » only what its author marked as a spoiler.
     */
    public enum SpoilerMode { READING, ALWAYS, NEVER }
}
