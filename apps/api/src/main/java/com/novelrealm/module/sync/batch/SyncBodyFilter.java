package com.novelrealm.module.sync.batch;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reads the body of a batch before the controller does, so that no batch can fill the memory of the server or fail
 * whole for one character. A batch sent compressed, {@code Content-Encoding: gzip}, is inflated; compressed or not, it
 * holds at most {@value #MAX_BODY_BYTES} bytes, past which it is refused with 413, and a body that says gzip but is not
 * is refused with 400. The characters no text may hold, which a site can put in a title, become U+FFFD
 * ({@link #withSafeText}), so that the batch applies rather than failing whole, which the app would send again and
 * again. The answers leave compressed by the server's own compression.
 */
@Component
class SyncBodyFilter extends OncePerRequestFilter {

    static final int MAX_BODY_BYTES = 10 * 1024 * 1024;
    static final String GZIP = "gzip";
    static final String SYNC_PATH = "/api/sync";

    private static final int BUFFER_BYTES = 8 * 1024;
    private static final byte QUOTE = '"';
    private static final byte BACKSLASH = '\\';
    private static final byte[] REPLACEMENT_ESCAPE = {'\\', 'u', 'f', 'f', 'f', 'd'};
    private static final int ESCAPE_LENGTH = 6;
    private static final int UTF8_LEAD_OF_SURROGATES = 0xED;
    private static final int UTF8_FIRST_SURROGATE_BYTE = 0xA0;
    private static final int UTF8_SEQUENCE_LENGTH = 3;
    private static final byte[] REPLACEMENT_UTF8 = {(byte) 0xEF, (byte) 0xBF, (byte) 0xBD};

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !SYNC_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);

            return;
        }

        byte[] body;

        try (InputStream read = compressed(request) ? new GZIPInputStream(request.getInputStream(), BUFFER_BYTES)
                : request.getInputStream()) {
            body = upToTheLimit(read);
        } catch (ZipException notGzip) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);

            return;
        }

        if (body.length > MAX_BODY_BYTES) {
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);

            return;
        }

        chain.doFilter(new ReadRequest(request, withSafeText(body)), response);
    }

    /**
     * The body with every character no text may hold replaced in its strings: a NUL, which PostgreSQL refuses in a
     * text column, and half of a surrogate pair, which its driver stores as "?", become U+FFFD. Each replacement takes
     * the bytes of what it replaces, so the body keeps its length; it is changed in place.
     */
    static byte[] withSafeText(byte[] body) {
        boolean inString = false;
        int index = 0;

        while (index < body.length) {
            int current = body[index] & 0xFF;

            if (current == QUOTE) {
                inString = !inString;
                index++;
            } else if (inString && current == BACKSLASH) {
                index = escapeEnd(body, index);
            } else if (inString && isRawSurrogate(body, index)) {
                System.arraycopy(REPLACEMENT_UTF8, 0, body, index, UTF8_SEQUENCE_LENGTH);
                index += UTF8_SEQUENCE_LENGTH;
            } else {
                index++;
            }
        }

        return body;
    }

    /**
     * Where the escape at {@code start} ends, once an unsafe one is replaced; a valid surrogate pair is kept whole.
     */
    private static int escapeEnd(byte[] body, int start) {
        if (start + 1 >= body.length || body[start + 1] != 'u') {
            return start + 2;
        }

        int unit = unitAt(body, start);

        if (unit < 0) {
            return start + 2;
        }

        if (Character.isHighSurrogate((char) unit) && Character.isLowSurrogate((char) unitAt(body,
                start + ESCAPE_LENGTH))) {
            return start + 2 * ESCAPE_LENGTH;
        }

        if (unit == 0 || Character.isSurrogate((char) unit)) {
            System.arraycopy(REPLACEMENT_ESCAPE, 0, body, start, ESCAPE_LENGTH);
        }

        return start + ESCAPE_LENGTH;
    }

    /** The code unit of the JSON unicode escape at {@code start}, -1 when there is none. */
    private static int unitAt(byte[] body, int start) {
        if (start + ESCAPE_LENGTH > body.length || body[start] != BACKSLASH || body[start + 1] != 'u') {
            return -1;
        }

        int unit = 0;

        for (int digit = start + 2; digit < start + ESCAPE_LENGTH; digit++) {
            int value = Character.digit(body[digit], 16);

            if (value < 0) {
                return -1;
            }

            unit = unit * 16 + value;
        }

        return unit;
    }

    /** Whether the bytes at {@code index} encode a surrogate in UTF-8, which a valid UTF-8 text never holds. */
    private static boolean isRawSurrogate(byte[] body, int index) {
        return (body[index] & 0xFF) == UTF8_LEAD_OF_SURROGATES && index + 2 < body.length
                && (body[index + 1] & 0xFF) >= UTF8_FIRST_SURROGATE_BYTE;
    }

    private static boolean compressed(HttpServletRequest request) {
        String encoding = request.getHeader(HttpHeaders.CONTENT_ENCODING);

        return encoding != null && GZIP.equals(encoding.strip().toLowerCase(Locale.ROOT));
    }

    /** The bytes read, one buffer past the limit at most, which tells a body too large. */
    private static byte[] upToTheLimit(InputStream read) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        byte[] buffer = new byte[BUFFER_BYTES];
        int count = read.read(buffer);

        while (count >= 0 && body.size() <= MAX_BODY_BYTES) {
            body.write(buffer, 0, count);
            count = read.read(buffer);
        }

        return body.toByteArray();
    }

    /** The request with its body read, which no longer names an encoding. */
    private static final class ReadRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        ReadRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            return new BodyStream(new ByteArrayInputStream(body));
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }

        @Override
        public @Nullable String getHeader(String name) {
            if (HttpHeaders.CONTENT_ENCODING.equalsIgnoreCase(name)) {
                return null;
            }

            return HttpHeaders.CONTENT_LENGTH.equalsIgnoreCase(name)
                    ? String.valueOf(body.length)
                    : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (HttpHeaders.CONTENT_ENCODING.equalsIgnoreCase(name)) {
                return Collections.emptyEnumeration();
            }

            return super.getHeaders(name);
        }
    }

    /** A body read from memory. */
    private static final class BodyStream extends ServletInputStream {

        private final ByteArrayInputStream bytes;

        BodyStream(ByteArrayInputStream bytes) {
            this.bytes = bytes;
        }

        @Override
        public int read() {
            return bytes.read();
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            return bytes.read(buffer, offset, length);
        }

        @Override
        public boolean isFinished() {
            return bytes.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener listener) {
            throw new UnsupportedOperationException("A body read from memory is never read asynchronously");
        }
    }
}
