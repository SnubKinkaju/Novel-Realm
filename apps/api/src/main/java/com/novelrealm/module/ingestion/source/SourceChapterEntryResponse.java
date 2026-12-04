package com.novelrealm.module.ingestion.source;

import java.math.BigDecimal;
import java.util.OptionalInt;

/**
 * A chapter the source lists, without its text.
 *
 * @param number its number at the source, which may have decimals, such as 1.5
 * @param title  empty when the source gives none
 */
public record SourceChapterEntryResponse(BigDecimal number, String title) {

    /**
     * The number of the chapter in the catalogue, which numbers chapters with integers: empty for a decimal number,
     * which the catalogue cannot hold.
     */
    public OptionalInt chapterNumber() {
        try {
            return OptionalInt.of(number.intValueExact());
        } catch (ArithmeticException ex) {
            return OptionalInt.empty();
        }
    }
}
