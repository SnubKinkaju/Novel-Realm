package com.novelrealm.platform.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class FileStorageServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
    private static final String AVATARS = "avatars";
    private static final String BANNERS = "banners";
    private static final int AVATAR_MEGABYTES = 2;
    private static final int BANNER_MEGABYTES = 4;
    private static final int AVATAR_LIMIT = AVATAR_MEGABYTES * 1024 * 1024;

    @TempDir
    private Path workspace;

    private Path uploads;
    private FileStorageService storage;

    @BeforeEach
    void createStorage() {
        uploads = workspace.resolve("uploads");
        storage = new FileStorageService(uploads.toString());
    }

    @Test
    void anAvatarIsWrittenUnderAvatarsWithTheExtensionOfItsBytes() {
        String publicUrl = storage.storeImage(file(PNG), 7L, AVATARS, AVATAR_MEGABYTES);

        assertThat(publicUrl).startsWith("/uploads/avatars/u7-").endsWith(".png");
        assertThat(uploads.resolve(publicUrl.substring(FileStorageService.PUBLIC_PREFIX.length()))).exists();
    }

    @Test
    void aBannerIsWrittenUnderBannersWhateverItsAnnouncedName() {
        assertThat(storage.storeImage(file(WEBP), 7L, BANNERS, BANNER_MEGABYTES))
                .startsWith("/uploads/banners/")
                .endsWith(".webp");
        assertThat(storage.storeImage(file(JPEG), 7L, BANNERS, BANNER_MEGABYTES)).endsWith(".jpg");
    }

    @Test
    void aMissingOrUnknownFileIsRefused() {
        assertThatThrownBy(() -> storage.storeImage(file(new byte[0]), 7L, AVATARS, AVATAR_MEGABYTES))
                .isInstanceOf(InvalidUploadException.class)
                .hasMessage(FileStorageService.MISSING_FILE);
        byte[] gif = {'G', 'I', 'F', '8'};
        assertThatThrownBy(() -> storage.storeImage(file(gif), 7L, AVATARS, AVATAR_MEGABYTES))
                .isInstanceOf(InvalidUploadException.class)
                .hasMessage(FileStorageService.UNSUPPORTED_FORMAT);
    }

    @Test
    void anAvatarOverTwoMegabytesIsRefusedWithItsLimit() {
        byte[] large = new byte[AVATAR_LIMIT + 1];
        System.arraycopy(PNG, 0, large, 0, PNG.length);

        assertThatThrownBy(() -> storage.storeImage(file(large), 7L, AVATARS, AVATAR_MEGABYTES))
                .isInstanceOf(InvalidUploadException.class)
                .hasMessage("Fichier trop volumineux (max 2 Mo)");
        assertThat(storage.storeImage(file(large), 7L, BANNERS, BANNER_MEGABYTES)).endsWith(".png");
    }

    @Test
    void deleteRemovesAStoredFile() {
        String publicUrl = storage.storeImage(file(PNG), 7L, AVATARS, AVATAR_MEGABYTES);

        storage.deleteIfLocal(publicUrl);

        assertThat(uploads.resolve(publicUrl.substring(FileStorageService.PUBLIC_PREFIX.length()))).doesNotExist();
    }

    @Test
    void deleteIgnoresAnExternalUrlAndAPathOutsideTheUploads() throws IOException {
        Path secret = Files.writeString(workspace.resolve("secret.txt"), "keep");

        storage.deleteIfLocal("/uploads/../secret.txt");
        storage.deleteIfLocal("https://lh3.googleusercontent.com/picture");
        storage.deleteIfLocal(null);

        assertThat(secret).exists();
    }

    private static MockMultipartFile file(byte[] content) {
        return new MockMultipartFile("file", "picture.gif", "image/gif", content);
    }
}
