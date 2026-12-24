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
@ConditionalOnProperty(name = "app.aop.service.enabled", havingValue = "true", matchIfMissing = true)
public class ServiceLoggingAspect {
    private final MethodTelemetry telemetry;
    private final long slowMillis;

    public ServiceLoggingAspect(MethodTelemetry telemetry,
            @Value("${app.aop.service.slow-ms:500}") long slowMillis) {
        this.telemetry = telemetry;
        this.slowMillis = slowMillis;
    }

    @Around("com.ai_powered_code_editor.aop.ApplicationPointcuts.services()")
    public Object observe(ProceedingJoinPoint invocation) throws Throwable {
        return telemetry.observe(invocation, "service", slowMillis);
    }
}
