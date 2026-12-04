package com.novelrealm.module.passage.activity;

import java.util.List;

/**
 * The activity of every block of a chapter in one call. {@code orphanedComments} counts the comments whose passage is
 * no longer in the chapter: they hang nowhere rather than on the wrong paragraph.
 */
record ChapterActivityResponse(List<BlockActivityResponse> blocks, long orphanedComments) {
}
