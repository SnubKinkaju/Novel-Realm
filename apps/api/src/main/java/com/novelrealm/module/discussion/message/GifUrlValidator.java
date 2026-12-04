package com.novelrealm.module.discussion.message;

import java.net.URI;
import java.util.Optional;

/**
 * Accepts the GIF URL a client attaches to a message only when it is an HTTPS URL of the GIF provider. Other readers
 * load the stored URL: any other host would turn each message into a tracker pointing at an arbitrary server.
 */
public final class GifUrlValidator {

    private static final String SCHEME = "https";
    private static final String PROVIDER_DOMAIN = "klipy.com";
    private static final String PROVIDER_SUBDOMAIN_SUFFIX = "." + PROVIDER_DOMAIN;

    private GifUrlValidator() {
    }

    /**
     * The stripped URL, or empty when no GIF is attached.
     *
     * @throws InvalidCommentException when the URL is malformed or does not come from the provider
     */
    public static Optional<String> requireProviderUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }

        String url = raw.strip();
        URI uri = parse(url);

        if (!SCHEME.equals(uri.getScheme()) || !isProviderHost(uri.getHost())) {
            throw new InvalidCommentException("Seuls les GIF du sélecteur sont acceptés");
        }

        return Optional.of(url);
    }

    private static URI parse(String url) {
        try {
            return URI.create(url);
        } catch (IllegalArgumentException malformed) {
            throw new InvalidCommentException("URL de GIF invalide");
        }
    }

    private static boolean isProviderHost(String host) {
        return host != null && (host.equals(PROVIDER_DOMAIN) || host.endsWith(PROVIDER_SUBDOMAIN_SUFFIX));
    }
}
