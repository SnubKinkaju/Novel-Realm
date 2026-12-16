package com.novelrealm.platform.security;

import jakarta.servlet.DispatcherType;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.LocaleResolver;

import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    private static final String API_PREFIX = "/api/";
    // Exists only where springdoc.api-docs.enabled is true: the dev profile and the tests.
    private static final String API_DESCRIPTION = "/v3/api-docs/**";

    private final AuthenticationSuccessHandler oAuth2SuccessHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    SecurityConfig(AuthenticationSuccessHandler oAuth2SuccessHandler, JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.oAuth2SuccessHandler = oAuth2SuccessHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    /**
     * The token alone authenticates a request. The session exists only for the round trip of the Google authorization
     * request (hence {@code IF_REQUIRED} rather than {@code STATELESS}), and the security context is never read from it
     * or written to it: the principal the Google flow leaves there is a numeric subject, which would hide the token and
     * break {@code authentication.getName()}, expected to be the email. An unauthenticated API call gets a 401 from
     * {@link ApiEntryPointAdapter} rather than a redirection to the Google sign-in.
     *
     * <p>The async and error dispatches of a request pass: the request dispatch that started them was authorized
     * already, {@link JwtAuthenticationFilter}, which runs once per request, does not authenticate them again, and a
     * refusal could not be written on the response of an event stream, which is already streaming.
     */
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, MessageSource messages, LocaleResolver locales, JsonMapper json)
            throws Exception {
        RequestMatcher apiRequests = request -> request.getRequestURI().startsWith(API_PREFIX);
        ApiEntryPointAdapter apiEntryPoint = new ApiEntryPointAdapter(messages, locales, json);

        http
                .cors(cors -> {
                })
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .securityContext(context -> context
                        .securityContextRepository(new RequestAttributeSecurityContextRepository()))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/releases/latest").permitAll()
                        .requestMatchers("/oauth2/**", "/login/**").permitAll()
                        .requestMatchers("/uploads/**").permitAll()
                        .requestMatchers(API_DESCRIPTION).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(apiEntryPoint, apiRequests))
                .oauth2Login(oauth -> oauth.successHandler(oAuth2SuccessHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
