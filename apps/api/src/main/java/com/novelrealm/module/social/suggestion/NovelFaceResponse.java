package com.novelrealm.module.social.suggestion;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.LocatorProjection;
import com.novelrealm.module.catalog.locator.NovelRefResponse;

/** {@code novelRef} locates the default edition of the novel at its source. */
public record NovelFaceResponse(long id, String title, @Nullable String coverUrl, @Nullable NovelRefResponse novelRef) {

    NovelFaceResponse located(LocatorProjection locators) {
        return new NovelFaceResponse(id, title, coverUrl, locators.novel(id));
    }
}
