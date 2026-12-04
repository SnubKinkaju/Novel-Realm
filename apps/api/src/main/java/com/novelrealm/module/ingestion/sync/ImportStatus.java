package com.novelrealm.module.ingestion.sync;

/** The steps of an import, in order, as the admin page names them. */
enum ImportStatus {
    FETCHING_DETAIL("fetching-detail"),
    LISTING_CHAPTERS("listing-chapters"),
    DOWNLOADING("downloading"),
    FINISHING("finishing");

    private final String label;

    ImportStatus(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
