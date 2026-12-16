package com.novelrealm.module.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.platform.web.PageResponse;

@WebMvcTest(controllers = MyCommentsController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
class MyCommentsControllerTest {

    private static final String EMAIL = "reader@example.com";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MyCommentsService myCommentsService;

    @Test
    @WithMockUser(EMAIL)
    void listsTheMessagesOfTheSignedInUserTwentyAtATimeByDefault() {
        MyCommentResponse comment = new MyCommentResponse(MyCommentResponse.Kind.PASSAGE, 10L, "Text", null, null,
                true, false, 7L, "Blades", null, 4L, 3, "Chapter", 1, "Passage", Instant.EPOCH, "0123456789abcdef",
                null, "fedcba9876543210", null, null);
        when(myCommentsService.list(EMAIL, 0, 20)).thenReturn(new PageResponse<>(List.of(comment), 0, 20, 1, 1));

        assertThat(mvc.get().uri("/api/users/me/comments"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"content": [{"kind": "PASSAGE", "id": 10, "body": "Text", "gifUrl": null,
                                      "gifPreviewUrl": null, "spoiler": true, "reply": false, "novelId": 7,
                                      "novelTitle": "Blades", "novelCoverUrl": null, "chapterId": 4,
                                      "chapterNumber": 3, "chapterTitle": "Chapter", "blockIndex": 1,
                                      "passageExcerpt": "Passage", "createdAt": "1970-01-01T00:00:00Z",
                                      "textHash": "0123456789abcdef", "prevHash": null,
                                      "nextHash": "fedcba9876543210", "novelRef": null,
                                      "chapterRef": null}],
                         "page": 0, "size": 20, "totalElements": 1, "totalPages": 1}
                        """);
    }

    @Test
    @WithMockUser(EMAIL)
    void passesTheAskedPageToTheService() {
        when(myCommentsService.list(EMAIL, 2, 5)).thenReturn(new PageResponse<>(List.of(), 2, 5, 0, 0));

        assertThat(mvc.get().uri("/api/users/me/comments").param("page", "2").param("size", "5"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isLenientlyEqualTo("{\"content\": [], \"page\": 2, \"size\": 5}");
    }
}
