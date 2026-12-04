package com.novelrealm.module.discussion.live;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.message.SourceKind;

/**
 * The data of the event {@code discussion} of the live stream of a chapter: which part of its discussion changed. No
 * content travels: the client fetches again what it shows of that kind, and of that block for a passage comment.
 *
 * @param blockIndex the block of a passage comment; null for a message under the chapter, or when the client should
 *                   fetch every block again
 */
public record ChapterLiveResponse(SourceKind kind, @Nullable Integer blockIndex) {

    static ChapterLiveResponse from(DiscussionChangedEvent event) {
        return new ChapterLiveResponse(event.kind(), event.blockIndex());
    }
}
