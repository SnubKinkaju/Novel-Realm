package com.novelrealm.module.discussion.vote;

import jakarta.validation.constraints.NotNull;

/**
 * A vote on a message, 1 for or -1 against. Voting the same way again removes the vote, the other way switches it: no
 * value is sent for the neutral state, which is the result of a gesture.
 */
public record VoteOnCommentRequest(
        @NotNull(message = "Le sens du vote est obligatoire")
        Integer value
) {}
