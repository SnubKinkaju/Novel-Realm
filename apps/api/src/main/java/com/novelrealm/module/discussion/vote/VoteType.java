package com.novelrealm.module.discussion.vote;

import java.util.Arrays;
import java.util.Optional;

/** The two ways to vote on a message, as stored: the neutral vote is the absence of a row. */
enum VoteType {
    FOR((short) 1),
    AGAINST((short) -1);

    private final short value;

    VoteType(short value) {
        this.value = value;
    }

    static Optional<VoteType> of(int value) {
        return Arrays.stream(values())
                .filter(type -> type.value == value)
                .findFirst();
    }

    short value() {
        return value;
    }
}
