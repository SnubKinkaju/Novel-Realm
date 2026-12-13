package com.novelrealm.platform.web;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

import com.novelrealm.platform.web.SafeTextValidator.SafeStringDeserializer;
import com.novelrealm.platform.web.ErrorKind.Platform;

@Configuration
class WebConfig implements WebMvcConfigurer {

    @Bean
    LocaleResolver localeResolver() {
        return new AcceptHeaderLocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest request) {
                var headers = Collections.list(request.getHeaders(HttpHeaders.ACCEPT_LANGUAGE));

                if (headers.isEmpty()) {
                    return Locale.FRENCH;
                }

                try {
                    var languages = Locale.LanguageRange.parse(String.join(",", headers));
                    Locale selected = Locale.lookup(languages, List.of(Locale.ENGLISH, Locale.FRENCH));

                    return Objects.requireNonNullElse(selected, Locale.ENGLISH);
                } catch (IllegalArgumentException malformed) {
                    return Locale.ENGLISH;
                }
            }
        };
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);

        return source;
    }

    /** Spring Boot registers every module bean in the JSON mapper of the API. */
    @Bean
    JacksonModule safeTextModule() {
        return new SimpleModule("safe-text").addDeserializer(String.class, new SafeStringDeserializer());
    }

    /** The error page reads the parameters of the request that failed: it keeps the answer of that failure. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SafeParameters()).excludePathPatterns("/error");
    }

    private static final class SafeParameters implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            for (Map.Entry<String, String[]> parameter : request.getParameterMap().entrySet()) {
                if (!Arrays.stream(parameter.getValue()).allMatch(SafeTextValidator::isSafe)) {
                    throw new ApiException(Platform.UNSAFE_CHARACTER);
                }
            }

            return true;
        }
    }
}
