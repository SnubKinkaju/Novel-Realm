package com.novelrealm.module.ingestion.source;

import java.math.BigDecimal;

/**
 * The text of a chapter at the source.
 *
 * @param number its number at the source, which may have decimals
 * @param body   empty when the source withholds it
 * @param locked whether the chapter is premium or not yet released: its text is withheld
 */
public record SourceChapterResponse(BigDecimal number, String title, String body, boolean locked) {

    /** Nothing to store: the chapter is locked or its text is empty. */
    public boolean isEmptyOrLocked() {
        return locked || body.isBlank();
    }
}
