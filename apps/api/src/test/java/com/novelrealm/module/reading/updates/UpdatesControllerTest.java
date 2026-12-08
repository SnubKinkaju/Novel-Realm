package com.novelrealm.module.reading.updates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(controllers = UpdatesController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(UpdatesControllerTest.EMAIL)
class UpdatesControllerTest {

    static final String EMAIL = "reader@example.com";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private UpdatesService updatesService;

    @Test
    void listsTheRecentUpdatesOfTheReader() {
        when(updatesService.recentUpdates(EMAIL)).thenReturn(List.of(new UpdateEntryResponse(21L, 4, "The Fourth", 7L,
                "Title", "cover.png", false, true, 35, Instant.parse("2026-01-02T03:04:05Z"))));

        assertThat(mvc.get().uri("/api/updates"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        [{"chapterId": 21, "chapterNumber": 4, "chapterTitle": "The Fourth", "novelId": 7,
                          "novelTitle": "Title", "novelCoverImageUrl": "cover.png", "read": false,
                          "bookmarked": true, "scrollPosition": 35, "publishedAt": "2026-01-02T03:04:05Z"}]
                        """);
    }
}
