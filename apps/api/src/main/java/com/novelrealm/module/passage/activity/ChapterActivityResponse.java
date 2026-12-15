package com.novelrealm.module.passage.activity;

import java.util.List;

/**
 * The activity of every block of a chapter in one call. {@code orphanedComments} counts the comments whose passage is
 * no longer in the chapter: they hang nowhere rather than on the wrong paragraph. {@code passages} gives the same
 * activity as it was written, one entry per anchor, for an app that places the anchors on its own blocks.
 */
record ChapterActivityResponse(
        List<BlockActivityResponse> blocks,
        long orphanedComments,
        List<PassageActivityResponse> passages
) {}
