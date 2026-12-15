package com.novelrealm.module.catalog.extension;

import java.util.Locale;
import java.util.Set;

/**
 * A source as its site file describes it.
 *
 * @param key      the key of the source, such as {@code chikari}
 * @param language the language it publishes in, a BCP 47 tag, or {@value #EVERY_LANGUAGE} for a site of several
 * @param hosts    the hosts of its base address and of its mirrors, in lower case
 */
public record ExtensionSiteResponse(String key, String language, Set<String> hosts) {

    /** The language of a site file that publishes in several. */
    public static final String EVERY_LANGUAGE = "all";

    public ExtensionSiteResponse {
        hosts = Set.copyOf(hosts);
    }

    public boolean publishesIn(String tag) {
        return EVERY_LANGUAGE.equals(language) || language.equalsIgnoreCase(tag);
    }

    public boolean isServedBy(String host) {
        return hosts.contains(host.toLowerCase(Locale.ROOT));
    }
}
