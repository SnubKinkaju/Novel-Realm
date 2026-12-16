package com.novelrealm.module.catalog.extension;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A source as its site file describes it.
 *
 * @param key      the key of the source, such as {@code chikari}
 * @param family   the key under which the catalogue keeps its novels: that of the site whose host and novels it shares,
 *                 {@code archiveofourown} for {@code archiveofourown-fr}, or its own key
 * @param language the language it publishes in, a BCP 47 tag, or {@value #EVERY_LANGUAGE} for a site of several
 * @param hosts      the hosts of its base address and of its mirrors, in lower case
 * @param coverHosts the hosts its site file names for its covers alone, such as a CDN under another domain, in lower
 *                   case
 */
public record ExtensionSiteResponse(String key, String family, String language, Set<String> hosts,
        Set<String> coverHosts) {

    /** The language of a site file that publishes in several. */
    public static final String EVERY_LANGUAGE = "all";

    private static final String WWW = "www.";

    public ExtensionSiteResponse {
        hosts = Set.copyOf(hosts);
        coverHosts = Set.copyOf(coverHosts);
    }

    /** A site whose file names no host for its covers. */
    public ExtensionSiteResponse(String key, String family, String language, Set<String> hosts) {
        this(key, family, language, hosts, Set.of());
    }

    public boolean publishesIn(String tag) {
        return EVERY_LANGUAGE.equals(language) || language.equalsIgnoreCase(tag);
    }

    public boolean isServedBy(String host) {
        return hosts.contains(host.toLowerCase(Locale.ROOT));
    }

    /**
     * Whether a cover at {@code host} is the site's: on one of its hosts or of the hosts of its covers, or on a
     * subdomain of one, as {@code cdn.chikari.moe} serves the covers of {@code chikari.moe}; {@code www.} counts for no
     * part of a domain. A lookalike such as {@code evilchikari.moe} is not.
     */
    public boolean servesCoversFrom(String host) {
        String lower = host.toLowerCase(Locale.ROOT);

        return Stream.concat(hosts.stream(), coverHosts.stream())
                .map(known -> known.startsWith(WWW) ? known.substring(WWW.length()) : known)
                .anyMatch(domain -> lower.equals(domain) || lower.endsWith("." + domain));
    }
}
