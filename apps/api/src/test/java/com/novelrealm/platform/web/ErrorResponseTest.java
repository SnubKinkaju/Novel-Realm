package com.novelrealm.platform.web;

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
        assertThat(response.getBody().status()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(response.getBody().message()).isEqualTo("Déjà pris");
        assertThat(response.getBody().timestamp()).isNotNull();
    }
}
