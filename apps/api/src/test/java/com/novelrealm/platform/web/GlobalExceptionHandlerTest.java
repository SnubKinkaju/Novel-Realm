package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
        assertThat(response.getBody().message()).isEqualTo(GlobalExceptionHandler.VALIDATION_FAILED);
        assertThat(response.getBody().errors())
                .containsEntry("pseudo", "Le pseudo doit faire entre 3 et 30 caractères");
    }

    @Test
    void multipartOverTheTransportLimitIsABadRequest() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMaxUploadSize(new MaxUploadSizeExceededException(TRANSPORT_LIMIT));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo(GlobalExceptionHandler.FILE_TOO_LARGE);
    }

    public record Profile(String pseudo) {
    }
}
