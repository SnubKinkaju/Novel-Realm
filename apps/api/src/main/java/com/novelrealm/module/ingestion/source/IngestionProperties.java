package com.novelrealm.module.ingestion.source;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The settings of the ingestion, under {@code novelrealm.ingestion}: each one can be overridden by its environment
 * variable, without a rebuild. The schedule, {@code novelrealm.ingestion.cron}, is read by the scheduler itself. See
 * docs/operations/configuration.md.
 *
 * @param enabled         whether the scheduled run does anything; the admin endpoints work either way
 * @param delayMs         the pause after each chapter download, to spare the source
 * @param catalogPageSize the page size when browsing the catalogue of the source
 * @param discoveryCap    the most new novels a run imports, so that a first run does not take the whole catalogue
 * @param skipNsfw        whether discovery leaves the adult novels out
 * @param maxRetries      the retries of a request on a transient error (429, 5xx, timeout)
 */
@ConfigurationProperties(prefix = "novelrealm.ingestion")
public record IngestionProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("500") long delayMs,
        @DefaultValue("24") int catalogPageSize,
        @DefaultValue("100") int discoveryCap,
        @DefaultValue("true") boolean skipNsfw,
        @DefaultValue("3") int maxRetries,
        @DefaultValue Source source) {

    /**
     * Where the novels come from, and how the requests present themselves to it.
     *
     * @param baseUrl   the address of the JSON API of the source
     * @param userAgent the User-Agent of the requests: the source blocks those of bots
     */
    public record Source(
            @DefaultValue("https://chikari.moe") String baseUrl,
            @DefaultValue("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36") String userAgent) {
    }
}
