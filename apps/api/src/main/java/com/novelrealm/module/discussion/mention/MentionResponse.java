package com.novelrealm.module.discussion.mention;

/**
 * A user mentioned by a message.
 *
 * @param handle the pseudo as it was typed in the body, which the client highlights
 * @param pseudo the current pseudo, which differs from the handle once the user renames
 */
public record MentionResponse(
        Long userId,
        String handle,
        String pseudo
) {}
