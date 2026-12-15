package com.novelrealm.module.catalog.sheet;

/**
 * A novel of a source known here, with what members made of its work.
 *
 * @param averageRating the average rating of the work, 0 while nobody reviewed it
 * @param ratingCount   the reviews of the work, which tell "not rated yet" from "rated low"
 * @param readerCount   the members who keep the work in their library
 */
public record SheetLookupResponse(
        String source, String address, Long novelId, Long editionId, double averageRating, long ratingCount,
        long readerCount) {}
