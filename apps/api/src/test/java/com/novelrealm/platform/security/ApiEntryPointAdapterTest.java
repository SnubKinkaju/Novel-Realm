package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ApiEntryPointAdapterTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ApiEntryPointAdapter entryPoint =
            new ApiEntryPointAdapter(messages(), new AcceptHeaderLocaleResolver(), JsonMapper.shared());

    @Test
    void aCallWithoutAValidTokenGetsAPlain401() throws IOException {
        entryPoint.commence(request, response, new InsufficientAuthenticationException("anonymous"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    void theTokenOfADeletedAccountGetsA401ThatSaysSoInTheLanguageOfTheCall() throws IOException {
        request.setAttribute(ApiEntryPointAdapter.ACCOUNT_DELETED, true);
        request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "fr");
        request.addPreferredLocale(Locale.FRENCH);

        entryPoint.commence(request, response, new InsufficientAuthenticationException("anonymous"));
        JsonNode body = JsonMapper.shared().readTree(response.getContentAsString());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("code").asString()).isEqualTo("ACCOUNT_DELETED");
        assertThat(body.get("message").asString()).isEqualTo("Ce compte a été supprimé.");
    }

    private static StaticMessageSource messages() {
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("ACCOUNT_DELETED", Locale.ENGLISH, "This account was deleted.");
        messages.addMessage("ACCOUNT_DELETED", Locale.FRENCH, "Ce compte a été supprimé.");

        return messages;
    }
}
