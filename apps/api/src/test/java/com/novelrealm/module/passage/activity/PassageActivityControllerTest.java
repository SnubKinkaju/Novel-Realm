package com.novelrealm.module.passage.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.security.JwtService;
import com.novelrealm.platform.security.SecurityConfig;
import com.novelrealm.platform.security.TokenService;
import com.novelrealm.platform.web.ApiException;

@WebMvcTest(PassageActivityController.class)
@Import(SecurityConfig.class)
class PassageActivityControllerTest {

    private static final String EMAIL = "reader@example.com";
    private static final String HEART = "❤️";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private PassageActivityService activityService;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AuthenticationSuccessHandler googleSignIn;

    @Test
    @WithMockUser(EMAIL)
    void givesTheActivityOfEveryBlockOfAChapter() {
        when(activityService.activity(EMAIL, 4L)).thenReturn(new ChapterActivityResponse(List.of(
                new BlockActivityResponse(2, 3, List.of(new EmojiTallyResponse(HEART, 4)), List.of(HEART))), 1));

        assertThat(mvc.get().uri("/api/chapters/4/activity"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"blocks": [{"blockIndex": 2, "commentCount": 3,
                                     "reactions": [{"emoji": "❤️", "count": 4}], "myReactions": ["❤️"]}],
                         "orphanedComments": 1}
                        """);
    }

    @Test
    @WithMockUser(EMAIL)
    void togglesAnEmojiOnABlock() {
        when(activityService.react(EMAIL, 4L, new ReactToPassageRequest(2, HEART))).thenReturn(
                new PassageReactionResponse(2, List.of(HEART), List.of(new EmojiTallyResponse(HEART, 1))));

        assertThat(mvc.put().uri("/api/chapters/4/passages/reactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockIndex\":2,\"emoji\":\"" + HEART + "\"}"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"blockIndex": 2, "myReactions": ["❤️"], "reactions": [{"emoji": "❤️", "count": 1}]}
                        """);
    }

    @Test
    @WithMockUser(EMAIL)
    void refusesAReactionWithoutEmoji() {
        assertThat(mvc.put().uri("/api/chapters/4/passages/reactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockIndex\":2,\"emoji\":\" \"}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(activityService, never()).react(any(), any(), any());
    }

    @Test
    @WithMockUser(EMAIL)
    void answersBadRequestForABlockOutsideTheChapter() {
        when(activityService.react(EMAIL, 4L, new ReactToPassageRequest(9, HEART)))
                .thenThrow(new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));

        assertThat(mvc.put().uri("/api/chapters/4/passages/reactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockIndex\":9,\"emoji\":\"" + HEART + "\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 400, "code": "PASSAGE_NOT_IN_CHAPTER", "args": {}}
                        """);
    }

    @Test
    @WithMockUser(EMAIL)
    void givesTheQuickBarOfEmojis() {
        assertThat(mvc.get().uri("/api/passages/emojis"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("[\"❤️\", \"😂\", \"🤯\", \"😭\", \"🔥\", \"😱\"]");
    }

    @Test
    void refusesAnAnonymousReader() {
        assertThat(mvc.get().uri("/api/chapters/4/activity"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
