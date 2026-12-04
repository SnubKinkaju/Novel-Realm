package com.novelrealm.module.passage.activity;

import java.util.List;

import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;

/**
 * The activity of one block, for the margin of the reader. {@code blockIndex} is resolved on the current version of
 * the chapter, so that the app never deals with text hashes; {@code myReactions} are the emojis the reader put on it.
 */
record BlockActivityResponse(
        int blockIndex,
        long commentCount,
        List<EmojiTallyResponse> reactions,
        List<String> myReactions
) {}
