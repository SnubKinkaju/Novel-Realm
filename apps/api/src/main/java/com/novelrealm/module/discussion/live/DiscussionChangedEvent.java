package com.novelrealm.module.discussion.live;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.message.SourceKind;

/**
 * A message of the discussion of a chapter was posted, edited or deleted, or its reactions or votes changed, in the
 * transaction under way. The readers of the chapter hear of it once it is committed.
 *
 * @param blockIndex the block of a passage comment, as the current version of the chapter numbers it; null for a
 *                   message under the chapter, and for a passage comment whose block is no longer in the chapter
 */
public record DiscussionChangedEvent(Long chapterId, SourceKind kind, @Nullable Integer blockIndex) {
}
