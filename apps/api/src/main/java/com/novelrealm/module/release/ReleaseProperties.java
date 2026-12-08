package com.novelrealm.module.release;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The release this server runs, under {@code app.release}. A server deployed by tools/server/deploy.sh receives its
 * version in {@code NOVELREALM_VERSION}; a development stack has none, and advertises no release. See
 * docs/operations/deployment.md.
 *
 * @param version        the version of the release, such as 1.3.0, or empty outside a release
 * @param minimumVersion the oldest version of the app that still works with this server, or empty: an older app
 *                       must update before it goes on
 * @param repository     the GitHub repository whose releases carry the APK, as owner/name
 */
@ConfigurationProperties(prefix = "app.release")
record ReleaseProperties(
        @DefaultValue("") String version,
        @DefaultValue("") String minimumVersion,
        @DefaultValue("SnubKinkaju/Novel-Realm") String repository) {
}
