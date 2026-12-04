package com.novelrealm.module.passage.activity;

import java.util.List;

import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;

/** The reactions of one block after the reader reacted, to refresh the margin without asking for the chapter. */
record PassageReactionResponse(
        int blockIndex,
        List<String> myReactions,
        List<EmojiTallyResponse> reactions
) {}
