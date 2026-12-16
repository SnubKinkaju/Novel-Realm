package com.novelrealm.module.catalog.chapterlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.catalog.chapterlist.EditionChaptersRequest.EditionAfterRequest;
import com.novelrealm.module.catalog.chapterlist.EditionChaptersResponse.EditionChapterResponse;

@WebMvcTest(controllers = EditionChapterController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(EditionChapterControllerTest.EMAIL)
class EditionChapterControllerTest {

    static final String EMAIL = "reader@example.com";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private EditionChapterListService chapterLists;

    @Test
    void answersTheChaptersOfEachEditionPastTheOneTheAppHolds() {
        EditionChaptersRequest request = new EditionChaptersRequest(
                List.of(new EditionAfterRequest(5L, 40L), new EditionAfterRequest(6L, null)));
        when(chapterLists.chaptersAfter(EMAIL, request)).thenReturn(List.of(
                new EditionChaptersResponse(5L, List.of(new EditionChapterResponse(41L, "/saga/2", "Two",
                        new BigDecimal("2.5"), 2, null, Instant.parse("2026-12-14T08:00:00Z"))), true),
                new EditionChaptersResponse(6L, List.of(), false)));

        assertThat(post("""
                {"editions": [{"editionId": 5, "afterChapterId": 40}, {"editionId": 6}]}
                """))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        [{"editionId": 5, "more": true,
                          "chapters": [{"id": 41, "address": "/saga/2", "name": "Two", "number": 2.5, "ordinal": 2,
                                        "publishedAt": null, "reportedAt": "2026-12-14T08:00:00Z"}]},
                         {"editionId": 6, "more": false, "chapters": []}]
                        """);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {"editions": []}                                     | editions                   | SIZE_OUT_OF_RANGE
            {}                                                   | editions                   | FIELD_REQUIRED
            {"editions": [{"editionId": 0}]}                     | editions[0].editionId      | INVALID_ID
            {"editions": [{"editionId": 5, "afterChapterId": -1}]} | editions[0].afterChapterId | VALUE_TOO_SMALL
            """)
    void refusesARequestOutOfShape(String body, String path, String code) {
        assertThat(post(body))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.violations[?(@.field == '" + path + "')].code").asArray()
                .contains(code);
        verify(chapterLists, never()).chaptersAfter(any(), any());
    }

    @Test
    void refusesMoreThanTwoHundredEditionsInOneRead() {
        String edition = "{\"editionId\": 5}";
        String body = "{\"editions\": [" + String.join(",", Collections.nCopies(201, edition)) + "]}";

        assertThat(post(body))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.violations[0].code").isEqualTo("SIZE_OUT_OF_RANGE");
    }

    private MockMvcTester.MockMvcRequestBuilder post(String body) {
        return mvc.post().uri("/api/editions/chapters").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
