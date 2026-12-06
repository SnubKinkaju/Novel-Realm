package com.novelrealm.module.social.suggestion;

import java.util.List;

import com.novelrealm.module.social.member.MemberFaceResponse;

/**
 * Why a reader is suggested, the strongest reason only: {@code novels} are up to three novels of the viewer's library
 * the reader shows publicly, out of {@code novelCount}; {@code faces} up to three members the viewer follows who follow
 * the reader, out of {@code faceCount}. The lists the kind does not use are empty.
 */
public record SuggestionReasonResponse(SuggestionKind kind, List<NovelFaceResponse> novels, long novelCount,
        List<MemberFaceResponse> faces, long faceCount) {

    public enum SuggestionKind { SHARED_NOVELS, FOLLOWED_BY, FOLLOWS_YOU, ACTIVE }
}
