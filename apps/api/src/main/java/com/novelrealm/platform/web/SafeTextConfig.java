package com.novelrealm.platform.web;

import java.util.Arrays;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

import com.novelrealm.platform.web.SafeTextValidator.SafeStringDeserializer;
import com.novelrealm.platform.web.SafeTextValidator.UnsafeParameterException;

/**
 * Applies {@link SafeTextValidator} to the text of every request: the JSON strings as the body is read, and the request
 * parameters before the controller is called. {@link GlobalExceptionHandler} answers both refusals with a 400.
 */
@Configuration
class SafeTextConfig implements WebMvcConfigurer {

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
                    throw new UnsafeParameterException(parameter.getKey());
                }
            }

            return true;
        }
    }
}
