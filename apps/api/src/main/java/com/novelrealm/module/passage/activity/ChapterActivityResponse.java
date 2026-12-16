package com.novelrealm.module.passage.activity;

import java.util.List;

/**
 * The activity of every block of a chapter in one call, by the index each anchor was written at. The server holds no
 * text to find a passage gone from the chapter, so {@code orphanedComments} is 0: the app counts those it cannot place.
 * {@code passages} gives the same activity as it was written, one entry per anchor, for the app to place on its own
 * blocks.
 */
record ChapterActivityResponse(
        List<BlockActivityResponse> blocks,
        long orphanedComments,
        List<PassageActivityResponse> passages
) {}
