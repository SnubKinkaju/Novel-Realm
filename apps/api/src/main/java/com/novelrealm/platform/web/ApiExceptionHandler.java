package com.novelrealm.platform.web;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.ExceptionHandlerExceptionResolver;
import org.springframework.web.servlet.support.RequestContextUtils;

import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.platform.web.ErrorKind.Platform;
import com.novelrealm.platform.web.ErrorResponse.Messages;
import com.novelrealm.platform.web.SafeTextValidator.UnsafeJsonTextException;
import com.novelrealm.platform.web.ValidationErrorResponse.FieldViolation;

@Configuration(proxyBeanMethods = false)
class ApiExceptionHandler implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String UNTRANSLATABLE_CHARACTER = "22021";

    private final MessageSource messages;
    private final JsonMapper json;

    ApiExceptionHandler(MessageSource messages, JsonMapper json) {
        this.messages = messages;
        this.json = json;
    }

    /** Module advice gets first refusal on its own exceptions, including its plain ResponseStatusExceptions. */
    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        var order = resolvers.listIterator();

        while (order.hasNext()) {
            if (order.next() instanceof ExceptionHandlerExceptionResolver) {
                order.add(this::resolve);
                resolvers.addFirst(this::beforeAdvice);

                return;
            }
        }

        throw new IllegalStateException("MVC exception advice is missing");
    }

    private @Nullable ModelAndView beforeAdvice(HttpServletRequest request, HttpServletResponse response,
            @Nullable Object handler, Exception exception) {
        if (securityFailure(exception)) {
            return null;
        }

        if (response.isCommitted() || exception instanceof AsyncRequestNotUsableException) {
            log.info("No error body written on a committed or disconnected response ({})", exception.getClass().getSimpleName());

            return new ModelAndView();
        }

        if (eventStream(request, response, handler)) {
            ErrorBody error = body(exception, new Messages(messages, RequestContextUtils.getLocale(request)));
            response.setStatus(error.status());

            return new ModelAndView();
        }

        // Scoped advice for ResponseStatusException also matches these Spring subclasses.
        if (exception instanceof ApiException || exception instanceof HandlerMethodValidationException
                || exception instanceof MaxUploadSizeExceededException) {
            return resolve(request, response, handler, exception);
        }

        return null;
    }

    private @Nullable ModelAndView resolve(HttpServletRequest request, HttpServletResponse response,
            @Nullable Object handler, Exception exception) {
        if (securityFailure(exception)) {
            return null;
        }

        if (response.isCommitted()) {
            log.info("No error body written after the response was committed", exception);

            return new ModelAndView();
        }

        Messages localized = new Messages(messages, RequestContextUtils.getLocale(request));
        ErrorBody body = body(exception, localized);

        if (exception instanceof org.springframework.web.ErrorResponse spring) {
            spring.getHeaders().forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
        }

        response.setStatus(body.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        try {
            response.getOutputStream().write(json.writeValueAsBytes(body));
        } catch (IOException disconnected) {
            log.info("Client disconnected while receiving an error response", disconnected);
        }

        return new ModelAndView();
    }

    private static ErrorBody body(Exception exception, Messages messages) {
        return switch (exception) {
            case ApiException api -> messages.body(api.code(), api.args());
            case MethodArgumentNotValidException invalid -> ValidationErrorResponse.from(invalid.getBindingResult(), messages);
            case HandlerMethodValidationException invalid when !invalid.isForReturnValue() -> ValidationErrorResponse.from(invalid, messages);
            case HttpMessageNotReadableException unreadable -> unreadable(unreadable, messages);
            case MethodArgumentTypeMismatchException invalid -> messages.body(Platform.INVALID_PARAMETER, Map.of("name", invalid.getName()));
            case MissingServletRequestParameterException missing -> messages.body(Platform.MISSING_PARAMETER, Map.of("name", missing.getParameterName()));
            case MissingServletRequestPartException missing -> messages.body(Platform.MISSING_PARAMETER, Map.of("name", missing.getRequestPartName()));
            case MaxUploadSizeExceededException ignored -> messages.body(Platform.FILE_TOO_LARGE);
            case org.springframework.web.ErrorResponse spring -> messages.forStatus(spring.getStatusCode().value());
            case TypeMismatchException invalid when !(invalid instanceof ConversionNotSupportedException) ->
                    messages.body(Platform.INVALID_PARAMETER, Map.of("name", Objects.requireNonNullElse(invalid.getPropertyName(), "parameter")));
            case DataIntegrityViolationException invalid when untranslatable(invalid) -> messages.body(Platform.UNSAFE_CHARACTER);
            default -> otherFailure(exception, messages);
        };
    }

    private static ErrorBody unreadable(HttpMessageNotReadableException exception, Messages messages) {
        if (exception.getMostSpecificCause() instanceof UnsafeJsonTextException unsafe) {
            var violation = FieldViolation.from(unsafe.field(), messages.body(Platform.UNSAFE_CHARACTER));

            return ValidationErrorResponse.body(messages.body(Platform.VALIDATION_FAILED), List.of(violation));
        }

        return messages.body(Platform.MALFORMED_BODY);
    }

    private static ErrorBody otherFailure(Exception exception, Messages messages) {
        ResponseStatus status = AnnotatedElementUtils.findMergedAnnotation(exception.getClass(), ResponseStatus.class);

        if (status != null) {
            return messages.forStatus(status.code().value());
        }

        if (exception.getCause() instanceof Exception cause) {
            return body(cause, messages);
        }

        log.error("Unhandled API exception", exception);

        return messages.body(Platform.INTERNAL_ERROR);
    }

    private static boolean securityFailure(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof AuthenticationException || cause instanceof AccessDeniedException) {
                return true;
            }
        }

        return false;
    }

    private static boolean untranslatable(DataIntegrityViolationException failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && UNTRANSLATABLE_CHARACTER.equals(sql.getSQLState())) {
                log.warn("Text refused by the database (SQLState {})", sql.getSQLState());

                return true;
            }
        }

        return false;
    }

    private static boolean eventStream(HttpServletRequest request, HttpServletResponse response, @Nullable Object handler) {
        String contentType = response.getContentType();

        if (contentType != null && namesEventStream(contentType)) {
            return true;
        }

        if (Collections.list(request.getHeaders(HttpHeaders.ACCEPT)).stream().anyMatch(ApiExceptionHandler::namesEventStream)) {
            return true;
        }

        RequestMapping mapping = handler instanceof HandlerMethod method ? method.getMethodAnnotation(RequestMapping.class) : null;

        return mapping != null && Arrays.asList(mapping.produces()).contains(MediaType.TEXT_EVENT_STREAM_VALUE);
    }

    private static boolean namesEventStream(String header) {
        try {
            return MediaType.parseMediaTypes(header).stream()
                    .anyMatch(type -> type.equalsTypeAndSubtype(MediaType.TEXT_EVENT_STREAM) && type.getQualityValue() > 0);
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }
}
