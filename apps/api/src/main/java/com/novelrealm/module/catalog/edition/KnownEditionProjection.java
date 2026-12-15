package com.novelrealm.module.catalog.edition;

/**
 * An edition known here, found by its source and its address, with what members made of its work.
 *
 * @param averageRating the average rating of the work, 0 while nobody reviewed it
 * @param ratingCount   the reviews of the work
 * @param readerCount   the members who keep the work in their library
 */
public record KnownEditionProjection(
        String source, String address, Long novelId, Long editionId, double averageRating, long ratingCount,
        long readerCount) {
}
