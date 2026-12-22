package com.ai_powered_code_editor.config;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "applicationAuditor")
public class JpaAuditConfig {
    @Bean
    public AuditorAware<String> applicationAuditor() {
        // Public registration, recovery and background workers have no authenticated principal.
        return () -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwt && auth.isAuthenticated()) {
                return Optional.of(jwt.getToken().getSubject());
            }
            return Optional.of("SYSTEM");
        };
    }
}
