package com.ai_powered_code_editor.config;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

/**
 * Local-only startup guard: do not create an unreachable OTLP exporter.
 * Re-evaluated on every JVM startup. Production configuration is untouched.
 */
public final class LocalOtlpAvailabilityPostProcessor
        implements EnvironmentPostProcessor, Ordered {

    static final String ENABLED = "management.otlp.tracing.export.enabled";
    static final String ENDPOINT = "management.otlp.tracing.endpoint";
    static final String ATTEMPTS = "app.observability.startup-probe-attempts";
    private static final String FALLBACK = "localOtlpAvailability";
    private final Log log;

    public LocalOtlpAvailabilityPostProcessor(DeferredLogFactory logs) {
        this.log = logs.getLog(LocalOtlpAvailabilityPostProcessor.class);
    }

    @Override
    public int getOrder() {
        // Run after ConfigData and OS/command-line properties have been loaded.
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment,
                                       SpringApplication application) {
        if (!environment.acceptsProfiles(Profiles.of("observability-local & !prod"))
                || !environment.getProperty(ENABLED, Boolean.class, false)
                || !environment.getProperty("management.tracing.enabled", Boolean.class, true)) {
            return;
        }

        String target = environment.getProperty(ENDPOINT, "http://127.0.0.1:4318/v1/traces");
        URI endpoint;
        try {
            endpoint = URI.create(target);
        } catch (IllegalArgumentException exception) {
            disable(environment, "Invalid local OTLP endpoint.");
            return;
        }

        // The guard applies only to the bundled unauthenticated local HTTP receiver.
        // Never probe a custom remote HTTPS endpoint, send credentials, or follow redirects.
        if (!isLocalHttpReceiver(endpoint)
                || !"http".equalsIgnoreCase(environment.getProperty(
                    "management.otlp.tracing.transport", "http"))) {
            log.info("Custom OTLP receiver configured; local availability probe skipped.");
            return;
        }

        int attempts = Math.max(1, Math.min(15,
                environment.getProperty(ATTEMPTS, Integer.class, 2)));
        for (int attempt = 1; attempt <= attempts; attempt++) {
            if (probe(endpoint)) {
                log.info("Local OTLP receiver available. Trace export enabled.");
                return;
            }
            if (attempt < attempts) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        disable(environment, "Local OTLP receiver did not accept the startup probe.");
    }

    private void disable(ConfigurableEnvironment environment, String reason) {
        environment.getPropertySources().addFirst(new MapPropertySource(
                FALLBACK, Map.of(ENABLED, false)));
        log.warn(reason + " Trace export disabled for this JVM run. "
                + "Application and Prometheus metrics remain enabled. "
                + "Start monitoring and restart the backend to enable traces.");
    }

    static boolean isLocalHttpReceiver(URI endpoint) {
        String host = endpoint.getHost();
        return "http".equalsIgnoreCase(endpoint.getScheme())
                && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host)
                    || "otel-collector".equalsIgnoreCase(host))
                && "/v1/traces".equals(endpoint.getPath())
                && endpoint.getUserInfo() == null
                && endpoint.getQuery() == null
                && endpoint.getFragment() == null;
    }

    static boolean probe(URI endpoint) {
        if (!isLocalHttpReceiver(endpoint)) return false;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) endpoint.toURL().openConnection(Proxy.NO_PROXY);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(1000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            byte[] emptyRequest = "{}".getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(emptyRequest.length);
            try (var output = connection.getOutputStream()) {
                output.write(emptyRequest);
            }
            return connection.getResponseCode() == 200;
        } catch (IOException | RuntimeException unavailable) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
