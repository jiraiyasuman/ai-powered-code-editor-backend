package com.ai_powered_code_editor.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
@ConditionalOnProperty(name = "app.aop.repository.enabled", havingValue = "true", matchIfMissing = false)
public class RepositoryPerformanceAspect {
    private final MethodTelemetry telemetry;
    private final long slowMillis;

    public RepositoryPerformanceAspect(MethodTelemetry telemetry,
            @Value("${app.aop.repository.slow-ms:250}") long slowMillis) {
        this.telemetry = telemetry;
        this.slowMillis = slowMillis;
    }

    @Around("com.ai_powered_code_editor.aop.ApplicationPointcuts.repositories()")
    public Object observe(ProceedingJoinPoint invocation) throws Throwable {
        return telemetry.observe(invocation, "repository", slowMillis);
    }
}
