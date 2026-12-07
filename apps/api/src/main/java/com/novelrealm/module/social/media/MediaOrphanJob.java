package com.novelrealm.module.social.media;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.platform.storage.FileStorageService;

/**
 * Removes the images no post carries a day after their upload: a composer closed before publishing, or the images of a
 * post since withdrawn. The files go once the rows are committed, so that a file is never served without its row and a
 * rolled-back sweep keeps the files of the rows it restores.
 */
@Component
class MediaOrphanJob {

    private final JdbcClient jdbc;
    private final FileStorageService storage;

    MediaOrphanJob(JdbcClient jdbc, FileStorageService storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    @Scheduled(cron = "0 20 * * * *")
    @Transactional
    public void sweep() {
        List<String> urls = jdbc.sql("""
                DELETE FROM social_media WHERE post_id IS NULL AND created_at < now() - interval '1 day' RETURNING url
                """).query((r, i) -> r.getString(1)).list();

        urls.forEach(storage::deleteAfterCommit);
    }
}
