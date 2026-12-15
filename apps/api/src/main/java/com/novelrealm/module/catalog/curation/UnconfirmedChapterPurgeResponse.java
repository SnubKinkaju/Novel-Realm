package com.novelrealm.module.catalog.curation;

/**
 * What the removal of the unconfirmed chapters of an edition did.
 *
 * @param removed how many chapters went, 0 when the edition held none
 */
public record UnconfirmedChapterPurgeResponse(Long editionId, int removed) {
}
