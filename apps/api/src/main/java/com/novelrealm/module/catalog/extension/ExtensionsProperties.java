package com.novelrealm.module.catalog.extension;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The settings of the copy of the index of the extensions, under {@code novelrealm.extensions}. See
 * docs/operations/configuration.md.
 *
 * @param indexUrl where {@code index.json} is read, as Spring resolves a resource: the raw file of the {@code main}
 *                 branch of novel-realm/extensions by default, which the app reads too, or a {@code file:} address of the repository's
 *                 {@code extensions/index.json} for a local stack. The site files are read relative to it.
 */
@ConfigurationProperties(prefix = "novelrealm.extensions")
record ExtensionsProperties(
        @DefaultValue("https://raw.githubusercontent.com/novel-realm/extensions/main/index.json")
        String indexUrl) {
}
