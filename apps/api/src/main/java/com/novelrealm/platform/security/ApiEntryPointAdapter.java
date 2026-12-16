package com.novelrealm.platform.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.LocaleResolver;

import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.platform.web.ErrorKind.Platform;
import com.novelrealm.platform.web.ErrorResponse;

/**
 * Answers an API call that carries no valid token with a 401. The answer has no body, except when the token belongs to
 * an account deleted since, on another device or on the web site: its body then carries {@code ACCOUNT_DELETED}, so
 * that the app forgets what it kept of the account instead of only signing out.
 *
 * <p>The refusal is written before the dispatcher runs, so the locale comes from the resolver of the API itself.
 */
class ApiEntryPointAdapter implements AuthenticationEntryPoint {

    /** The request attribute {@link JwtAuthenticationFilter} sets for the token of a deleted account. */
    static final String ACCOUNT_DELETED = ApiEntryPointAdapter.class.getName() + ".accountDeleted";

    private final MessageSource messages;
    private final LocaleResolver locales;
    private final JsonMapper json;

    ApiEntryPointAdapter(MessageSource messages, LocaleResolver locales, JsonMapper json) {
        this.messages = messages;
        this.locales = locales;
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException refusal) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());

        if (request.getAttribute(ACCOUNT_DELETED) == null) {
            return;
        }

        ErrorResponse body = ErrorResponse.of(Platform.ACCOUNT_DELETED, messages, locales.resolveLocale(request));

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getOutputStream().write(json.writeValueAsBytes(body));
    }
}
