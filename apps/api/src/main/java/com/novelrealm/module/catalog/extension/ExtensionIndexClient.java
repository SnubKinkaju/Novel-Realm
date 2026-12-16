package com.novelrealm.module.catalog.extension;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.module.catalog.extension.ExtensionIndexResponse.IndexedSite;

/**
 * Reads the index of the extensions and its site files through the {@link ResourceLoader} of Spring, from
 * {@code novelrealm.extensions.index-url}, a site file relative to the index as the app resolves it. The files are
 * read leniently: a key the server does not know is ignored, so that a newer format does not break an older server.
 */
@Component
class ExtensionIndexClient {

    private static final Logger log = LoggerFactory.getLogger(ExtensionIndexClient.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /** Far above the few kilobytes of a file, so that a wrong address cannot fill the memory. */
    private static final int MAX_FILE_BYTES = 1 << 20;

    /** A site file of {@code sites/<language>/}, as the schema of the index writes it: never above the index. */
    private static final Pattern SITE_PATH = Pattern.compile("sites/[a-z]{2,3}(-[A-Za-z0-9]+)*/[a-z0-9-]+\\.json");
    private static final Set<String> NETWORK_PROTOCOLS = Set.of("http", "https");
    private static final String SECURE_SCHEME = "https";
    private static final String DIGEST = "SHA-256";

    private final Resource index;

    ExtensionIndexClient(ExtensionsProperties properties, ResourceLoader resources) {
        this.index = resources.getResource(properties.indexUrl());
    }

    /**
     * The site files the index lists; an entry without a key or with a path out of {@code sites/} is left out. The
     * optional {@code identity} of an entry names the site whose novels it shares, as a language variant does.
     *
     * @throws IOException when the index cannot be read or holds no list of sites
     */
    ExtensionIndexResponse readIndex() throws IOException {
        JsonNode sites = tree(read(index)).path("sites");

        if (!sites.isArray()) {
            throw new IOException("The index of the extensions at " + index + " lists no sites");
        }

        List<IndexedSite> listed = new ArrayList<>();

        for (JsonNode site : sites) {
            String key = site.path("key").asString("");
            IndexedSite entry = new IndexedSite(key, site.path("path").asString(""),
                    blankToNull(site.path("sha256").asString("")), blankToNull(site.path("language").asString("")),
                    Objects.requireNonNullElse(blankToNull(site.path("identity").asString("")), key));

            if (entry.key().isBlank() || !SITE_PATH.matcher(entry.path()).matches()) {
                log.warn("Entry of the index of the extensions skipped: key '{}', path '{}'.", entry.key(), entry.path());
            } else {
                listed.add(entry);
            }
        }

        return new ExtensionIndexResponse(List.copyOf(listed));
    }

    /**
     * The site file of an entry, whose bytes must have the digest the index gives.
     *
     * @throws IOException when the file cannot be read, differs from its digest or has no https base address
     */
    ExtensionSiteResponse readSite(IndexedSite entry) throws IOException {
        byte[] bytes = read(index.createRelative(entry.path()));
        requireDigest(entry, bytes);
        JsonNode site = tree(bytes);
        Set<String> hosts = new LinkedHashSet<>();
        Set<String> coverHosts = new LinkedHashSet<>();

        hosts.add(requireHttpsHost(site.path("baseUrl").asString(""), entry));
        addHttpsHosts(site.path("mirrors"), hosts);
        addHttpsHosts(site.path("coverHosts"), coverHosts);

        String language = blankToNull(site.path("language").asString(""));

        if (language == null) {
            language = Objects.requireNonNullElse(entry.language(), "");
        }

        return new ExtensionSiteResponse(entry.key(), entry.family(), language, hosts, coverHosts);
    }

    private static void addHttpsHosts(JsonNode addresses, Set<String> hosts) {
        for (JsonNode address : addresses) {
            String host = httpsHost(address.asString(""));

            if (host != null) {
                hosts.add(host);
            }
        }
    }

    private static byte[] read(Resource resource) throws IOException {
        try (InputStream body = open(resource)) {
            byte[] bytes = body.readNBytes(MAX_FILE_BYTES + 1);

            if (bytes.length > MAX_FILE_BYTES) {
                throw new IOException(resource + " is larger than " + MAX_FILE_BYTES + " bytes");
            }

            return bytes;
        }
    }

    /** A network address is read with bounded delays, which the connection of a {@link Resource} does not set. */
    private static InputStream open(Resource resource) throws IOException {
        URL url = resource.getURL();

        if (!NETWORK_PROTOCOLS.contains(url.getProtocol())) {
            return resource.getInputStream();
        }

        URLConnection connection = url.openConnection();
        connection.setConnectTimeout((int) CONNECT_TIMEOUT.toMillis());
        connection.setReadTimeout((int) READ_TIMEOUT.toMillis());

        return connection.getInputStream();
    }

    private static JsonNode tree(byte[] bytes) throws IOException {
        try {
            return JsonMapper.shared().readTree(bytes);
        } catch (JacksonException unreadable) {
            throw new IOException("An extension file is not JSON", unreadable);
        }
    }

    private static void requireDigest(IndexedSite entry, byte[] bytes) throws IOException {
        if (entry.sha256() == null) {
            return;
        }

        try {
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance(DIGEST).digest(bytes));

            if (!digest.equalsIgnoreCase(entry.sha256())) {
                throw new IOException("The file of " + entry.key() + " is not the one the index lists");
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is part of every JVM", impossible);
        }
    }

    private static String requireHttpsHost(String address, IndexedSite entry) throws IOException {
        String host = httpsHost(address);

        if (host == null) {
            throw new IOException("The file of " + entry.key() + " has no https base address");
        }

        return host;
    }

    private static @Nullable String httpsHost(String address) {
        try {
            URI uri = new URI(address);

            return SECURE_SCHEME.equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    ? uri.getHost().toLowerCase(Locale.ROOT)
                    : null;
        } catch (URISyntaxException notAnAddress) {
            return null;
        }
    }

    private static @Nullable String blankToNull(String value) {
        return value.isBlank() ? null : value;
    }
}
