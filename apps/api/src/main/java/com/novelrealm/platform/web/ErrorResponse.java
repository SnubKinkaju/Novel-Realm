package com.novelrealm.platform.web;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.novelrealm.platform.web.ErrorKind.Platform;

sealed interface ErrorBody permits ErrorResponse, ValidationErrorResponse {
    int status();
}

public record ErrorResponse(int status, String code, Map<String, String> args, String message, Instant timestamp) implements ErrorBody {

    public ErrorResponse(int status, String message) {
        this(status, statusCode(status), message);
    }

    private ErrorResponse(int status, Platform code, String message) {
        this(status, code.name(), statusArgs(status, code), message, Instant.now());
    }

    public static ResponseEntity<ErrorResponse> respond(HttpStatus status, @Nullable String message) {
        String said = Objects.requireNonNullElse(message, status.getReasonPhrase());

        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), said));
    }

    /** The body of {@code code}, which takes no argument: for a refusal written before any controller runs. */
    public static ErrorResponse of(ErrorKind code, MessageSource source, Locale locale) {
        return new Messages(source, locale).body(code);
    }

    private static Platform statusCode(int status) {
        return switch (HttpStatus.resolve(status)) {
            case BAD_REQUEST -> Platform.REQUEST_INVALID;
            case UNAUTHORIZED -> Platform.AUTHENTICATION_REQUIRED;
            case FORBIDDEN -> Platform.ACCESS_FORBIDDEN;
            case NOT_FOUND -> Platform.RESOURCE_NOT_FOUND;
            case METHOD_NOT_ALLOWED -> Platform.METHOD_NOT_ALLOWED;
            case NOT_ACCEPTABLE -> Platform.RESPONSE_NOT_ACCEPTABLE;
            case CONFLICT -> Platform.REQUEST_CONFLICT;
            case GONE -> Platform.RESOURCE_GONE;
            case UNSUPPORTED_MEDIA_TYPE -> Platform.UNSUPPORTED_MEDIA_TYPE;
            case TOO_MANY_REQUESTS -> Platform.TOO_MANY_REQUESTS;
            case INTERNAL_SERVER_ERROR -> Platform.INTERNAL_ERROR;
            case SERVICE_UNAVAILABLE -> Platform.SERVICE_UNAVAILABLE;
            case null, default -> Platform.HTTP_ERROR;
        };
    }

    private static Map<String, String> statusArgs(int status, Platform code) {
        return code == Platform.HTTP_ERROR ? Map.of("status", Integer.toString(status)) : Map.of();
    }

    record Messages(MessageSource source, Locale locale) {

        ErrorResponse body(ErrorKind code) {
            return body(code, Map.of());
        }

        ErrorResponse body(ErrorKind code, Map<String, ?> values) {
            Map<String, String> args = new LinkedHashMap<>();

            for (String name : code.args()) {
                args.put(name, Objects.requireNonNull(values.get(name), name).toString());
            }

            Object[] ordered = code.args().stream().map(values::get).toArray();
            String message = source.getMessage(code.name(), ordered, locale);

            return new ErrorResponse(code.status().value(), code.name(), args, message, Instant.now());
        }

        ErrorResponse forStatus(int status) {
            Platform code = statusCode(status);
            ErrorResponse error = body(code, statusArgs(status, code));

            return new ErrorResponse(status, error.code(), error.args(), error.message(), error.timestamp());
        }
    }
}
