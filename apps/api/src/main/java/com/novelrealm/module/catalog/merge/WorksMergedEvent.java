package com.novelrealm.module.catalog.merge;

/**
 * An administrator merged two works: the editions of the absorbed work belong to the kept work now, with their
 * chapters. It is published in the transaction of the merge, before the row of the absorbed work is deleted: each
 * module moves what it holds of the absorbed work to the kept one there, or its rows go with that row.
 */
public record WorksMergedEvent(Long keptNovelId, Long absorbedNovelId) {}
