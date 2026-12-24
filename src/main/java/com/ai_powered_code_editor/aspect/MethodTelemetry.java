package com.ai_powered_code_editor.aspect;

import com.ai_powered_code_editor.exception.ExistDataException;
import com.ai_powered_code_editor.exception.FormValidationException;
import com.ai_powered_code_editor.exception.IllegalStatusException;
import com.ai_powered_code_editor.exception.LoginRateLimitExceededException;
import com.ai_powered_code_editor.exception.PatternMismatchException;
import com.ai_powered_code_editor.exception.RecoveryRateLimitExceededException;
import com.ai_powered_code_editor.exception.RefreshReplayException;
import com.ai_powered_code_editor.exception.ResourceNotFoundException;
import com.ai_powered_code_editor.exception.SuccessException;
import com.ai_powered_code_editor.exception.TooManyLoginRequestsException;
import com.ai_powered_code_editor.exception.ValidationException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.aspectj.lang.ProceedingJoinPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.util.concurrent.TimeUnit;

/** Records bounded method-level telemetry without reading invocation arguments or results. */
@Component
public class MethodTelemetry {
    private static final Logger log = LoggerFactory.getLogger(MethodTelemetry.class);
    private static final String METRIC = "app.method.execution";
    private final ObjectProvider<MeterRegistry> registries;

    public MethodTelemetry(ObjectProvider<MeterRegistry> registries) {
        this.registries = registries;
    }

    public Object observe(ProceedingJoinPoint invocation, String layer, long slowMillis)
            throws Throwable {
        String component = component(invocation, layer);
        String method = invocation.getSignature().getName();
        long start = System.nanoTime();
        Throwable failure = null;
        log.debug("Method started; layer={} component={} method={}", layer, component, method);
        try {
            return invocation.proceed();
        } catch (Throwable ex) {
            failure = ex;
            throw ex; // Preserve exactly the original exception and transaction semantics.
        } finally {
            long elapsed = System.nanoTime() - start;
            long millis = TimeUnit.NANOSECONDS.toMillis(elapsed);
            String outcome = failure == null ? "returned" : "exception";
            record(layer, component, method, outcome, elapsed);
            if (failure != null) {
                // Never pass the throwable or its message to the logger.
                String type = failure.getClass().getSimpleName();
                if ("service".equals(layer) && !expectedFailure(failure)) {
                    log.error("Method failed; layer={} component={} method={} type={} durationMs={}",
                            layer, component, method, type, millis);
                } else {
                    log.debug("Method threw; layer={} component={} method={} type={} durationMs={}",
                            layer, component, method, type, millis);
                }
            }
            if (slowMillis > 0 && millis >= slowMillis) {
                log.warn("Slow method; layer={} component={} method={} outcome={} durationMs={}",
                        layer, component, method, outcome, millis);
            } else if (failure == null) {
                log.debug("Method returned; layer={} component={} method={} durationMs={}",
                        layer, component, method, millis);
            }
        }
    }

    private void record(String layer, String component, String method, String outcome, long nanos) {
        try {
            MeterRegistry registry = registries.getIfUnique();
            if (registry == null) return;
            Timer.builder(METRIC)
                    .description("Elapsed time of a proxied application method")
                    .tags("layer", layer, "component", component, "method", method, "outcome", outcome)
                    .register(registry)
                    .record(nanos, TimeUnit.NANOSECONDS);
        } catch (RuntimeException ex) {
            // Telemetry must not turn a successful business call into an error
            // or replace an original application exception.
            log.debug("Method metric unavailable; type={}", ex.getClass().getSimpleName());
        }
    }

    private static String component(ProceedingJoinPoint invocation, String layer) {
        if ("repository".equals(layer)) {
            // Prefer the concrete application repository interface over generic CRUD
            // declaring types and generated proxy names.
            for (Class<?> type : ClassUtils.getAllInterfaces(invocation.getThis())) {
                if (type.getPackageName().equals("com.ai_powered_code_editor.repository")) {
                    return type.getSimpleName();
                }
            }
        }
        Object target = invocation.getTarget();
        return target == null ? invocation.getSignature().getDeclaringType().getSimpleName()
                : ClassUtils.getUserClass(target).getSimpleName();
    }

    private static boolean expectedFailure(Throwable ex) {
        return ex instanceof AuthenticationException || ex instanceof AccessDeniedException
                || ex instanceof ValidationException || ex instanceof FormValidationException
                || ex instanceof ResourceNotFoundException || ex instanceof ExistDataException
                || ex instanceof IllegalStatusException || ex instanceof PatternMismatchException
                || ex instanceof LoginRateLimitExceededException || ex instanceof TooManyLoginRequestsException
                || ex instanceof RecoveryRateLimitExceededException || ex instanceof RefreshReplayException
                || ex instanceof SuccessException;
    }
}
