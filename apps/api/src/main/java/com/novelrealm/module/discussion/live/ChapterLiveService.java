package com.novelrealm.module.discussion.live;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.platform.stream.EventStreamService;

/**
 * The live streams of the chapters, one topic per chapter, held by its readers while the chapter is on their screen.
 * A chapter takes any number of readers.
 */
@Service
class ChapterLiveService {

    static final String EVENT = "discussion";

    private static final String TOPIC_PREFIX = "chapter:";
    private static final int ANY_NUMBER = Integer.MAX_VALUE;

    private final EventStreamService streams;
    private final ChapterCatalogService chapterCatalog;

    ChapterLiveService(EventStreamService streams, ChapterCatalogService chapterCatalog) {
        this.streams = streams;
        this.chapterCatalog = chapterCatalog;
    }

    /**
     * Empty when the chapter does not exist, rather than an exception: an error body could not be written as an event
     * stream, the only type the client of a stream accepts.
     */
    Optional<SseEmitter> open(Long chapterId) {
        if (chapterCatalog.chaptersByIds(List.of(chapterId)).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(streams.open(topicOf(chapterId), ANY_NUMBER));
    }

    void announce(DiscussionChangedEvent event) {
        ChapterLiveResponse change = ChapterLiveResponse.from(event);

        streams.publish(topicOf(event.chapterId()), EVENT, () -> change);
    }

    static String topicOf(Long chapterId) {
        return TOPIC_PREFIX + chapterId;
    }
}
