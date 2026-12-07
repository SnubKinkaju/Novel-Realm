package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class GlobalExceptionHandlerTest {

    private static final long TRANSPORT_LIMIT = 5L * 1024 * 1024;

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void invalidBodyAnswersEachFieldWithItsMessage() throws NoSuchMethodException {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Profile("x"), "profile");
        result.rejectValue("pseudo", "Size", "Le pseudo doit faire entre 3 et 30 caractères");
        MethodParameter parameter = new MethodParameter(Profile.class.getDeclaredConstructor(String.class), 0);

        ResponseEntity<ValidationErrorResponse> response =
                handler.handleValidation(new MethodArgumentNotValidException(parameter, result));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).message())
                .isEqualTo(GlobalExceptionHandler.VALIDATION_FAILED);
        assertThat(response.getBody().errors())
                .containsEntry("pseudo", "Le pseudo doit faire entre 3 et 30 caractères");
    }

    @Test
    void multipartOverTheTransportLimitIsABadRequest() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMaxUploadSize(new MaxUploadSizeExceededException(TRANSPORT_LIMIT));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).message())
                .isEqualTo(GlobalExceptionHandler.FILE_TOO_LARGE);
    }

    @Test
    void aStaleSelectionIsAConflictWithItsCode() {
        ResponseEntity<SelectionConflictException.SelectionConflictResponse> response =
                handler.handleSelectionConflict(SelectionConflictException.stale());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).code()).isEqualTo("STALE_SELECTION");
    }

    @Test
    void aTextRefusedByTheDatabaseIsABadRequest() {
        DataIntegrityViolationException violation = new DataIntegrityViolationException("could not execute statement",
                new SQLException("invalid byte sequence for encoding \"UTF8\": 0x00", "22021"));

        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrity(violation);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).message()).isEqualTo(SafeTextValidator.UNSAFE_CHARACTER);
    }

    @Test
    void anyOtherIntegrityViolationIsLeftToSpring() {
        DataIntegrityViolationException violation = new DataIntegrityViolationException("could not execute statement",
                new SQLException("duplicate key value violates unique constraint", "23505"));

        assertThatThrownBy(() -> handler.handleDataIntegrity(violation)).isSameAs(violation);
    }

    @Test
    void aBodyThatIsNotJsonIsLeftToSpring() {
        HttpMessageNotReadableException unreadable = new HttpMessageNotReadableException(
                "JSON parse error", new IllegalStateException("unexpected end"), new MockHttpInputMessage(new byte[0]));

        assertThatThrownBy(() -> handler.handleUnreadable(unreadable)).isSameAs(unreadable);
    }

    public record Profile(String pseudo) {
    }
}
