package com.novelrealm.module.release;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The server and app versions under {@code app.release}. A server-only release still offers the APK from an
 * earlier tag. See docs/operations/deployment.md.
 *
 * @param version        the version of the release, such as 1.3.0, or empty outside a release
 * @param appVersion     the release carrying the APK, or empty for deployments that supplied only the server version
 * @param minimumVersion the oldest version of the app that still works with this server, or empty: an older app
 *                       must update before it goes on
 * @param repository     the GitHub repository whose releases carry the APK, as owner/name
 */
@ConfigurationProperties(prefix = "app.release")
record ReleaseProperties(
        @DefaultValue("") String version,
        @DefaultValue("") String appVersion,
        @DefaultValue("") String minimumVersion,
        @DefaultValue("novel-realm/Novel-Realm") String repository) {
}
