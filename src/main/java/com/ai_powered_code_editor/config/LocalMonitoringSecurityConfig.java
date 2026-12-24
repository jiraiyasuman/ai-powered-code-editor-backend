package com.ai_powered_code_editor.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
@Profile("observability-local & !prod")
public class LocalMonitoringSecurityConfig {

    @Value("${management.server.port:8082}")
    private int managementPort;

    @Value("${server.port:8081}")
    private int applicationPort;

    @Bean
    @Order(1)
    public SecurityFilterChain actuatorSecurityFilterChain(
            HttpSecurity http) throws Exception {

        if (managementPort <= 0 || managementPort == applicationPort) {
            throw new IllegalStateException("Local monitoring requires a separate management port");
        }

        var endpoints = new OrRequestMatcher(
                EndpointRequest.toLinks(),
                EndpointRequest.to(
                        "health",
                        "info",
                        "metrics",
                        "prometheus"
                )
        );

        http
            .securityMatcher(request ->
                request.getLocalPort() == managementPort
                    && endpoints.matches(request))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/**")
                .permitAll()
                .anyRequest()
                .denyAll()
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )
            .requestCache(cache -> cache.disable());

        return http.build();
    }
}