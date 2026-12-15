package com.novelrealm.module.passage.annotation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The settings of the passage anchors, under {@code novelrealm.passage}. See docs/operations/configuration.md.
 *
 * @param verifyHashes    whether the hashes and texts the app sends are compared with those of the text of the chapter
 *                        while the server still holds it, a hash that differs being refused
 * @param backfillAnchors whether the API fills, at its start, the neighbours and the excerpt of the reactions and
 *                        comments written before the anchors kept them
 */
@ConfigurationProperties(prefix = "novelrealm.passage")
public record PassageProperties(
        @DefaultValue("true") boolean verifyHashes,
        @DefaultValue("true") boolean backfillAnchors) {
}
