package com.novelrealm.module.catalog.browsing;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.novelrealm.platform.web.RevalidationFilter;

/**
 * The clients keep the page of a novel as they keep its chapters, and revalidate it by its ETag at each call. It holds
 * nothing of the member who asks. The path takes a number only, so the paged searches beside it stay out of the cache.
 */
@Configuration
class NovelRevalidationConfig {

    @Bean
    RevalidationFilter novelRevalidationFilter() {
        return new RevalidationFilter("/api/novels/{id:\\d+}");
    }
}
