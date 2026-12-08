package com.novelrealm.module.social.member;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * {@code tabs} are the tabs the viewer sees, in their order; {@code ownerOnlyTabs} are those of them members do not
 * see, for the owner only. Everything past the identity is null or empty when the viewer cannot read the profile.
 * {@code followsYou} says the member follows the viewer, who can then follow back. {@code knownFollowers} are up to three
 * of the member's followers whom the viewer follows, out of {@code knownFollowerCount}; none for the owner or a preview.
 * {@code blocked} says the viewer blocked the member, who then shows the identity alone, with no action; a member who
 * blocked the viewer has no profile for them.
 */
public record MemberProfileResponse(MemberSummaryResponse member, MemberAudience audience, boolean privateProfile,
        @Nullable String bannerUrl, @Nullable Long followerCount, @Nullable Long followingCount,
        boolean muted, boolean reported, List<MemberSection> sections, List<MemberAction> actions,
        List<ShowcaseNovelResponse> showcase, List<SharedShelfResponse> sharedShelves,
        List<ProfileTabKind> tabs, List<ProfileTabKind> ownerOnlyTabs, @Nullable String accent,
        @Nullable Long pinnedPostId, @Nullable Instant memberSince, @Nullable Long postCount, boolean followsYou,
        List<MemberFaceResponse> knownFollowers, long knownFollowerCount, boolean blocked) {

    public enum MemberAudience { OWNER, MEMBERS, FOLLOWERS, LIMITED }
    public enum MemberSection { OVERVIEW, ACTIVITY, SHOWCASE, LIBRARY, NOTEBOOK }
    public enum MemberAction { EDIT, SHARE, SETTINGS, FOLLOW, REQUEST_FOLLOW, CANCEL_REQUEST, UNFOLLOW, BLOCK, MUTE, UNMUTE, REPORT }
    public enum ProfileTabKind { QUOTES, COMMENTS, ACTIVITY, LIBRARY, STATS }

    public record ShowcaseNovelResponse(long id, String title, String author, @Nullable String coverImageUrl) {}
    public record SharedShelfResponse(long id, String name, long novelCount, List<String> coverUrls) {}
}
