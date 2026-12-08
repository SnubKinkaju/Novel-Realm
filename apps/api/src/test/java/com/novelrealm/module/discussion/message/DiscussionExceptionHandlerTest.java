package com.novelrealm.module.discussion.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.novelrealm.platform.web.ErrorResponse;

class DiscussionExceptionHandlerTest {

    private final DiscussionExceptionHandler handler = new DiscussionExceptionHandler();

    @Test
    void aBurstOfMessagesIsTooManyRequests() {
        ResponseEntity<ErrorResponse> response =
                handler.handleCommentRateLimited(new CommentRateLimitedException(15));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getBody()).isNotNull();
        ErrorResponse body = Objects.requireNonNull(response.getBody());
        assertThat(body.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(body.message())
                .isEqualTo("Doucement — attends 15 secondes avant de publier à nouveau");
    }

    @Test
    void tooManyMentionsIsABadRequest() {
        ResponseEntity<ErrorResponse> response =
                handler.handleInvalidMention(new InvalidMentionException("trop de mentions"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).message()).isEqualTo("trop de mentions");
    }

    @Test
    void anInvalidMessageIsABadRequest() {
        ResponseEntity<ErrorResponse> response =
                handler.handleInvalidComment(new InvalidCommentException("Ce n'est pas un emoji valide"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).message()).isEqualTo("Ce n'est pas un emoji valide");
    }
}
