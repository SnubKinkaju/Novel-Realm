package com.novelrealm.module.passage.activity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;

/**
 * The reactions of one block after the reader reacted, to refresh the margin without asking for the chapter, with the
 * hashes the reaction was anchored by: those of the block, and of the blocks before and after it.
 */
record PassageReactionResponse(
        int blockIndex,
        List<String> myReactions,
        List<EmojiTallyResponse> reactions,
        String textHash,
        @Nullable String prevHash,
        @Nullable String nextHash
) {}
