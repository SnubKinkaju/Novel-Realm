package com.novelrealm.module.passage.activity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;

/**
 * The activity of one passage as its comments and reactions were anchored, left for the app to place: the index of its
 * block when they were written, a hint only, the hash of the block and those of the blocks before and after it, absent
 * on the first and the last block and on anchors written before they were kept. Several passages may land on one block
 * of the current text, or on none.
 */
record PassageActivityResponse(
        int blockIndex,
        String textHash,
        @Nullable String prevHash,
        @Nullable String nextHash,
        long commentCount,
        List<EmojiTallyResponse> reactions,
        List<String> myReactions
) {}
