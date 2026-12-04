package com.novelrealm.module.reading.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(controllers = UserStatsController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
class UserStatsControllerTest {

    private static final String EMAIL = "reader@example.com";
    private static final int MULTIPLE_CHOICES = 300;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private UserStatsService userStatsService;

    @Test
    @WithMockUser(EMAIL)
    void returnsTheStatisticsOfTheSignedInReader() {
        when(userStatsService.getStats(EMAIL)).thenReturn(new UserStatsResponse(12, 4, 1, 2, 9, 3, 5));

        assertThat(mvc.get().uri("/api/users/me/stats"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"chaptersRead": 12, "novelsFollowed": 4, "novelsCompleted": 1, "chaptersFavorited": 2,
                         "readingDays": 9, "currentStreak": 3, "longestStreak": 5}
                        """);
    }

    @Test
    void refusesAnAnonymousReader() {
        assertThat(mvc.get().uri("/api/users/me/stats")).satisfies(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(MULTIPLE_CHOICES));

        verifyNoInteractions(userStatsService);
    }
}
