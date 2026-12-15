package com.novelrealm.module.catalog.sheet;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.novelrealm.module.catalog.extension.ExtensionIndexService;
import com.novelrealm.module.catalog.extension.ExtensionSiteResponse;
import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.platform.web.ApiException;

/**
 * The checks of a report against the site of its source, beyond the shape its record checks: the source is one of the
 * extensions, publishes in the language reported, and every address is on its site. An address on one of its hosts is
 * kept relative to it, as the app stores it, so that both forms name the same page. The app reads a relative address
 * after the root of the site, as Mihon's sources do: one that does not start with a single slash, or holds a control
 * character, could lead it to another host, as {@code @evil.example/x} after {@code https://site} does.
 */
@Component
class SheetValidator {

    private static final Pattern SCHEME = Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]*:");
    private static final Set<String> WEB_SCHEMES = Set.of("http", "https");
    private static final String NETWORK_PATH = "//";
    private static final String SECURE_SCHEME = "https:";
    private static final String ROOT = "/";

    /** A path from the root of the site: one slash, then anything but a second slash or a backslash. */
    private static final Pattern SITE_PATH = Pattern.compile("^/(?![/\\\\])\\P{Cntrl}*$");

    private final ExtensionIndexService extensionIndex;

    SheetValidator(ExtensionIndexService extensionIndex) {
        this.extensionIndex = extensionIndex;
    }

    /**
     * The report with every address relative to the site of its source.
     *
     * @throws com.novelrealm.module.catalog.extension.UnknownSourceException when the index lists no such source
     * @throws ApiException {@code SOURCE_LANGUAGE_MISMATCH} when the source does not publish in the language reported,
     *     {@code ADDRESS_NOT_ON_SOURCE} when an address is on another site
     */
    SheetReportRequest validated(SheetReportRequest report) {
        ExtensionSiteResponse site = extensionIndex.requireSite(report.source());

        if (!site.publishesIn(report.language())) {
            throw new ApiException(CatalogErrorKind.SOURCE_LANGUAGE_MISMATCH);
        }

        List<SheetChapterRequest> chapters = report.chapters().stream()
                .map(chapter -> new SheetChapterRequest(relativeAddress(site, chapter.address()), chapter.name(),
                        chapter.number(), chapter.publishedAt()))
                .toList();

        return new SheetReportRequest(report.source(), relativeAddress(site, report.address()), report.language(),
                report.title(), report.author(), report.description(), report.coverUrl(), report.status(),
                report.genres(), chapters);
    }

    /**
     * The address relative to the site: as it is when it names no host, else its path, query and fragment; either way a
     * path from the root of the site.
     */
    static String relativeAddress(ExtensionSiteResponse site, String address) {
        String trimmed = address.strip();
        String absolute = trimmed.startsWith(NETWORK_PATH) ? SECURE_SCHEME + trimmed : trimmed;

        if (!SCHEME.matcher(absolute).find()) {
            return sitePath(trimmed);
        }

        URI page = parsed(absolute);
        String host = page.getHost();

        if (page.getScheme() == null || !WEB_SCHEMES.contains(page.getScheme().toLowerCase(Locale.ROOT))
                || host == null || !site.isServedBy(host)) {
            throw new ApiException(CatalogErrorKind.ADDRESS_NOT_ON_SOURCE);
        }

        return sitePath(pathOf(page));
    }

    private static String sitePath(String path) {
        if (!SITE_PATH.matcher(path).matches()) {
            throw new ApiException(CatalogErrorKind.ADDRESS_NOT_ON_SOURCE);
        }

        return path;
    }

    private static String pathOf(URI page) {
        String path = page.getRawPath() == null || page.getRawPath().isEmpty() ? ROOT : page.getRawPath();
        String query = page.getRawQuery() == null ? "" : "?" + page.getRawQuery();
        String fragment = page.getRawFragment() == null ? "" : "#" + page.getRawFragment();

        return path + query + fragment;
    }

    private static URI parsed(String address) {
        try {
            return new URI(address);
        } catch (URISyntaxException malformed) {
            throw new ApiException(CatalogErrorKind.ADDRESS_NOT_ON_SOURCE);
        }
    }
}
