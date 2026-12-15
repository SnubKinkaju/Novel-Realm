package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * What tells a chapter of an edition apart from the others, without its text.
 *
 * @param chapterNumber the ordinal of the chapter within its edition, which the server gives
 * @param title         the name the source gives it, empty when it gave none
 * @param sourceNumber  the number the source gives it, decimals included, null when the source gave none
 * @param address       its address at the source, null for a chapter stored before the reports
 * @param unconfirmedBy the member whose report alone vouches for it, null once another member listed it, and for a
 *                      chapter the ingestion stored or the member who created the edition reported
 * @param listedLate    whether a report added it before chapters the edition held, so that its ordinal comes after
 *                      chapters it precedes at the source
 */
public record EditionChapterProjection(
        Long id, int chapterNumber, String title, @Nullable BigDecimal sourceNumber, @Nullable String address,
        @Nullable Long unconfirmedBy, boolean listedLate) {

    /** The number the chapter is ordered by: the source's, else its ordinal. */
    public BigDecimal orderNumber() {
        return sourceNumber != null ? sourceNumber : BigDecimal.valueOf(chapterNumber);
    }

    /** Whether more than one member's word stands for the chapter, or the ingestion's, or the creator's. */
    public boolean confirmed() {
        return unconfirmedBy == null;
    }

    /** The same chapter at this address, as a link gives it to a chapter stored without one. */
    public EditionChapterProjection at(String newAddress) {
        return new EditionChapterProjection(
                id, chapterNumber, title, sourceNumber, newAddress, unconfirmedBy, listedLate);
    }

    public EditionChapterProjection asConfirmed() {
        return new EditionChapterProjection(id, chapterNumber, title, sourceNumber, address, null, listedLate);
    }

    /** The same chapter as a report revised it: its title and number as listed, on the word of {@code member}. */
    public EditionChapterProjection revised(
            String newTitle, @Nullable BigDecimal newNumber, @Nullable Long member) {
        return new EditionChapterProjection(id, chapterNumber, newTitle, newNumber, address, member, listedLate);
    }
}
