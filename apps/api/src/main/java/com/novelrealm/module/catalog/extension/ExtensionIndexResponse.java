package com.novelrealm.module.catalog.extension;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * What the server reads of {@code index.json}: the site files it lists. The themes stay out, since a report names a
 * site.
 */
record ExtensionIndexResponse(List<IndexedSite> sites) {

    /**
     * A site file of the index.
     *
     * @param key      the key of the source, such as {@code chikari}
     * @param path     the file, relative to the index, such as {@code sites/en/chikari.json}
     * @param sha256   the digest of its bytes, null when the index gives none
     * @param language the language the index gives, null when it gives none
     * @param family   the key of the site whose novels this one shares, such as {@code archiveofourown} for
     *                 {@code archiveofourown-fr}: the {@code identity} of the entry, or its own key
     */
    record IndexedSite(String key, String path, @Nullable String sha256, @Nullable String language, String family) {}
}
