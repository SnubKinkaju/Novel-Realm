package com.novelrealm.module.catalog.chapter;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.novelrealm.platform.web.RevalidationFilter;

/**
 * The clients keep the chapters and ask for them again by their ETag: the list of a long novel weighs hundreds of
 * kilobytes, and a chapter is read again at every reopening. They revalidate them at each call, so that a chapter
 * edited by the ingestion shows at once.
 */
@Configuration
class ChapterRevalidationConfig {

    @Bean
    RevalidationFilter chapterRevalidationFilter() {
        return new RevalidationFilter(
                "/api/chapters/{id}", "/api/chapters/novel/{novelId}", "/api/editions/{editionId}/chapters");
    }
}
