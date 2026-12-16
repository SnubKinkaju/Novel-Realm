package com.novelrealm.module.sync.cover;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.sync.cover.SyncCoverService.StoredCover;
import com.novelrealm.module.sync.failure.SyncErrorKind;
import com.novelrealm.platform.web.ApiException;

@WebMvcTest(controllers = SyncCoverController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(SyncCoverControllerTest.EMAIL)
class SyncCoverControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final String HASH = "3fa405a8301ace34d11cf44a816080b8f0e49a48fbd048b8aef1543a8c58bdb6";
    private static final MockMultipartFile IMAGE = new MockMultipartFile("image", "cover.jpg", "image/jpeg",
            new byte[] {1, 2, 3});

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private SyncCoverService covers;

    @Test
    void takesTheImageOfACoverUnderItsHash() {
        assertThat(mvc.put().uri("/api/sync/covers/{sha256}", HASH).multipart().file(IMAGE).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);

        verify(covers).upload(eq(EMAIL), eq(HASH), any());
    }

    @Test
    void answersTheCodeOfAnImageThatDoesNotHashToItsName() {
        doThrow(new ApiException(SyncErrorKind.SYNC_COVER_HASH_MISMATCH)).when(covers).upload(any(), any(), any());

        assertThat(mvc.put().uri("/api/sync/covers/{sha256}", HASH).multipart().file(IMAGE).with(csrf()))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.code").isEqualTo("SYNC_COVER_HASH_MISMATCH");
    }

    @Test
    void servesTheImageOfACoverWithItsType(@TempDir Path folder) throws IOException {
        Path file = Files.write(folder.resolve("cover.png"), new byte[] {4, 5, 6});
        when(covers.download(EMAIL, HASH)).thenReturn(new StoredCover(file, MediaType.IMAGE_PNG));

        assertThat(mvc.get().uri("/api/sync/covers/{sha256}", HASH))
                .hasStatusOk()
                .hasContentType(MediaType.IMAGE_PNG)
                .body().isEqualTo(new byte[] {4, 5, 6});
    }

    @Test
    void answersNotFoundForACoverTheMemberNeverSent() {
        when(covers.download(EMAIL, HASH)).thenThrow(new ApiException(SyncErrorKind.SYNC_COVER_NOT_FOUND));

        assertThat(mvc.get().uri("/api/sync/covers/{sha256}", HASH))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.code").isEqualTo("SYNC_COVER_NOT_FOUND");
    }
}
