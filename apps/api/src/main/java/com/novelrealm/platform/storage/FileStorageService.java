package com.novelrealm.platform.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * The uploaded images on disk: they are written under the upload directory, which {@link UploadsConfig} serves under
 * {@code /uploads/**}, and the database keeps their public path. The format is read from the first bytes
 * of the file, never from the name or the content type the client announces.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    static final String PUBLIC_PREFIX = "/uploads/";

    static final String MISSING_FILE = "Aucun fichier reçu";
    static final String UNSUPPORTED_FORMAT = "Format non pris en charge (JPG, PNG ou WebP)";
    private static final String TOO_LARGE = "Fichier trop volumineux (max %d Mo)";
    private static final String READ_FAILURE = "Lecture du fichier envoyé impossible";
    private static final String WRITE_FAILURE = "Écriture du fichier impossible";

    private static final String FILE_NAME = "u%d-%s.%s";
    private static final long BYTES_PER_MEGABYTE = 1024L * 1024;

    private static final List<ImageFormat> FORMATS = List.of(
            new ImageFormat("jpg", new Signature(0, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})),
            new ImageFormat("png", new Signature(0, new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})),
            new ImageFormat("webp", new Signature(0, new byte[] {'R', 'I', 'F', 'F'}),
                    new Signature(8, new byte[] {'W', 'E', 'B', 'P'})));

    private final Path root;

    FileStorageService(@Value("${app.upload-dir:uploads}") String uploadDirectory) {
        this.root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
    }

    /**
     * Stores an image of an owner under this directory of the uploads, within its size limit, and returns its public
     * path.
     *
     * @throws InvalidUploadException when the file is missing, too large, or not a JPEG, PNG or WebP image
     */
    public String storeImage(MultipartFile file, Long ownerId, String directory, int maximumMegabytes) {
        if (file == null || file.isEmpty()) {
            throw new InvalidUploadException(MISSING_FILE);
        }

        if (file.getSize() > maximumMegabytes * BYTES_PER_MEGABYTE) {
            throw new InvalidUploadException(TOO_LARGE.formatted(maximumMegabytes));
        }

        byte[] bytes = read(file);
        String extension = detectExtension(bytes)
                .orElseThrow(() -> new InvalidUploadException(UNSUPPORTED_FORMAT));

        String fileName = FILE_NAME.formatted(ownerId, UUID.randomUUID(), extension);
        write(root.resolve(directory), fileName, bytes);

        return PUBLIC_PREFIX + directory + "/" + fileName;
    }

    /**
     * Deletes a stored file from its public path. An external URL (a Google picture) or a path that leaves the upload
     * directory is ignored, and so is a disk error: a file left orphaned on disk is better than a failed request.
     */
    public void deleteIfLocal(String publicUrl) {
        if (publicUrl == null || !publicUrl.startsWith(PUBLIC_PREFIX)) {
            return;
        }

        Path target = root.resolve(publicUrl.substring(PUBLIC_PREFIX.length())).normalize();

        if (!target.startsWith(root)) {
            return;
        }

        try {
            Files.deleteIfExists(target);
        } catch (IOException exception) {
            log.warn("Could not delete the upload {}", target, exception);
        }
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(READ_FAILURE, exception);
        }
    }

    private static void write(Path directory, String fileName, byte[] bytes) {
        try {
            Files.createDirectories(directory);
            Files.write(directory.resolve(fileName), bytes);
        } catch (IOException exception) {
            throw new UncheckedIOException(WRITE_FAILURE, exception);
        }
    }

    private static Optional<String> detectExtension(byte[] bytes) {
        return FORMATS.stream()
                .filter(format -> format.matches(bytes))
                .map(ImageFormat::extension)
                .findFirst();
    }

    private record ImageFormat(String extension, Signature... signatures) {

        boolean matches(byte[] bytes) {
            return Arrays.stream(signatures).allMatch(signature -> signature.matches(bytes));
        }
    }

    private record Signature(int offset, byte[] expected) {

        boolean matches(byte[] bytes) {
            int end = offset + expected.length;

            return bytes.length >= end && Arrays.equals(bytes, offset, end, expected, 0, expected.length);
        }
    }
}
