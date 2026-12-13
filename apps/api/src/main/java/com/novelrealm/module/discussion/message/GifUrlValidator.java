package com.novelrealm.module.discussion.message;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.novelrealm.platform.web.ApiException;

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
     * @throws ApiException when the URL is malformed or does not come from the provider
     */
    public static Optional<String> requireProviderUrl(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }

        String url = raw.strip();
        URI uri = parse(url);

        if (!SCHEME.equals(uri.getScheme()) || !isProviderHost(uri.getHost())) {
            throw new ApiException(DiscussionErrorKind.GIF_NOT_FROM_PICKER);
        }

        return Optional.of(url);
    }

    /**
     * Whether a stored URL is an HTTPS URL of the provider: a message older than this check may keep one from
     * elsewhere.
     */
    public static boolean isProviderUrl(String url) {
        try {
            URI uri = URI.create(url.strip());

            return SCHEME.equals(uri.getScheme()) && isProviderHost(uri.getHost());
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private static URI parse(String url) {
        try {
            return URI.create(url);
        } catch (IllegalArgumentException malformed) {
            throw new ApiException(DiscussionErrorKind.GIF_URL_INVALID);
        }
    }

    private static boolean isProviderHost(@Nullable String host) {
        return host != null && (host.equals(PROVIDER_DOMAIN) || host.endsWith(PROVIDER_SUBDOMAIN_SUFFIX));
    }

    /**
     * A GIF of the provider attached to a message: the animation, its still, and what the picker knew of it, the
     * provider's id and size, so that another reader can keep it among their favourite GIFs. A GIF sent by an older
     * client comes without them.
     */
    public record GifAttachment(
            String url,
            String previewUrl,
            @Nullable String providerId,
            @Nullable Integer width,
            @Nullable Integer height) {

        /** Keys derived from a URL are told apart from the provider's ids, which never take this prefix. */
        private static final String URL_KEY_PREFIX = "url-";
        private static final int URL_KEY_HEX_LENGTH = 32;

        /**
         * The GIF a request attaches, its URLs checked; empty when none is attached. Without a still, the animation
         * stands for it.
         *
         * @throws ApiException when a URL is malformed or does not come from the provider
         */
        public static Optional<GifAttachment> attached(@Nullable String url, @Nullable String previewUrl) {
            Optional<String> still = GifUrlValidator.requireProviderUrl(previewUrl);

            return GifUrlValidator.requireProviderUrl(url)
                    .map(gif -> new GifAttachment(gif, still.orElse(gif), null, null, null));
        }

        /** The same GIF with what the picker knew of it; a blank id counts as none. */
        public GifAttachment describedAs(@Nullable String id, @Nullable Integer gifWidth, @Nullable Integer gifHeight) {
            String provided = id == null || id.isBlank() ? null : id.strip();

            return new GifAttachment(url, previewUrl, provided, gifWidth, gifHeight);
        }

        /**
         * The key under which a reader keeps a stored GIF among their favourites: the provider's id, or, for a GIF
         * stored before its id was, a key derived from its URL. Null when no GIF is attached or when it does not come
         * from the provider, since the favourites would refuse it.
         */
        public static @Nullable String favoriteKey(@Nullable String url, @Nullable String providerId) {
            if (url == null || !GifUrlValidator.isProviderUrl(url)) {
                return null;
            }

            return providerId != null ? providerId : URL_KEY_PREFIX + digestOf(url);
        }

        private static String digestOf(String url) {
            try {
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));

                return HexFormat.of().formatHex(digest).substring(0, URL_KEY_HEX_LENGTH);
            } catch (NoSuchAlgorithmException missing) {
                throw new IllegalStateException(missing);
            }
        }
    }
}
