package com.novelrealm.module.social.suggestion;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.social.member.MemberSummaryResponse;

/** {@code reason} is null only for a reader close to a profile whom nothing ties to the viewer. */
public record MemberSuggestionResponse(MemberSummaryResponse member, @Nullable SuggestionReasonResponse reason) {}
