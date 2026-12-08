package com.novelrealm.platform.web;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ErrorResponseTest {

    @Test
    void respondRepeatsTheStatusInTheBodyWithTheMessage() {
        ResponseEntity<ErrorResponse> response = ErrorResponse.respond(HttpStatus.CONFLICT, "Déjà pris");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(Objects.requireNonNull(response.getBody()).status()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(response.getBody().message()).isEqualTo("Déjà pris");
        assertThat(response.getBody().timestamp()).isNotNull();
    }
}
