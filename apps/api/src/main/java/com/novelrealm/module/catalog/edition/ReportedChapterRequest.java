package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * A chapter a member reported, as the edition stores it: without its text, which the app reads from the source.
 *
 * @param chapterNumber the ordinal the server gives it within its edition
 * @param title         the name the source gives it, cut to the width of its column
 * @param sourceNumber  the number the source gives it, null when it gave none
 * @param address       its address at the source, the key of the chapter within its edition
 * @param publishedAt   when the source published it, null when the source does not say
 * @param listedLate    whether the report lists it before chapters the edition held already
 */
public record ReportedChapterRequest(
        int chapterNumber, String title, @Nullable BigDecimal sourceNumber, String address,
        @Nullable Instant publishedAt, boolean listedLate) {
}
