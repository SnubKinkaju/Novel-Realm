package com.novelrealm.module.discussion.live;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Tells the readers of a chapter that its discussion changed, once the change is committed and can be read. */
@Component
class ChapterLiveListener {

    private final ChapterLiveService liveService;

    ChapterLiveListener(ChapterLiveService liveService) {
        this.liveService = liveService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onChanged(DiscussionChangedEvent event) {
        liveService.announce(event);
    }
}
