package com.ai_powered_code_editor.config;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogs;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class LocalOtlpAvailabilityPostProcessorTest {
    @Test
    void readyReceiverEnablesTracesAndUnavailableReceiverDisablesOnlyExport() throws Exception {
        AtomicInteger status = new AtomicInteger(200);
        AtomicInteger requests = new AtomicInteger();
        HttpServer receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receiver.createContext("/v1/traces", exchange -> {
            requests.incrementAndGet();
            assertEquals("POST", exchange.getRequestMethod());
            assertEquals("{}", new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(status.get(), -1);
            exchange.close();
        });
        receiver.start();
        try {
            String endpoint = "http://127.0.0.1:" + receiver.getAddress().getPort() + "/v1/traces";
            var processor = new LocalOtlpAvailabilityPostProcessor(new DeferredLogs());
            var application = new SpringApplication();
            var ready = environment("observability-local", endpoint);
            processor.postProcessEnvironment(ready, application);
            assertTrue(ready.getProperty(LocalOtlpAvailabilityPostProcessor.ENABLED, Boolean.class));

            status.set(503);
            var unavailable = environment("observability-local", endpoint);
            processor.postProcessEnvironment(unavailable, application);
            assertFalse(unavailable.getProperty(LocalOtlpAvailabilityPostProcessor.ENABLED, Boolean.class));
            assertTrue(unavailable.getProperty("management.tracing.enabled", Boolean.class));
            assertTrue(unavailable.getProperty("management.prometheus.metrics.export.enabled", Boolean.class));
            assertEquals(2, requests.get());

            var production = environment("prod", endpoint);
            processor.postProcessEnvironment(production, application);
            assertTrue(production.getProperty(LocalOtlpAvailabilityPostProcessor.ENABLED, Boolean.class));
            assertEquals(2, requests.get());

            var disabled = environment("observability-local", endpoint);
            disabled.setProperty(LocalOtlpAvailabilityPostProcessor.ENABLED, "false");
            processor.postProcessEnvironment(disabled, application);
            assertEquals(2, requests.get());
        } finally {
            receiver.stop(0);
        }
    }

    @Test
    void rejectsRemoteOrCredentialedProbeTargets() {
        assertTrue(LocalOtlpAvailabilityPostProcessor.isLocalHttpReceiver(
                URI.create("http://otel-collector:4318/v1/traces")));
        assertFalse(LocalOtlpAvailabilityPostProcessor.isLocalHttpReceiver(
                URI.create("https://remote.example/v1/traces")));
        assertFalse(LocalOtlpAvailabilityPostProcessor.isLocalHttpReceiver(
                URI.create("http://user:pass@localhost:4318/v1/traces")));
        assertFalse(LocalOtlpAvailabilityPostProcessor.isLocalHttpReceiver(
                URI.create("http://localhost:4318/v1/traces?secret=value")));
    }

    private MockEnvironment environment(String profile, String endpoint) {
        var environment = new MockEnvironment();
        environment.setActiveProfiles(profile);
        return environment
                .withProperty(LocalOtlpAvailabilityPostProcessor.ENABLED, "true")
                .withProperty(LocalOtlpAvailabilityPostProcessor.ENDPOINT, endpoint)
                .withProperty(LocalOtlpAvailabilityPostProcessor.ATTEMPTS, "1")
                .withProperty("management.tracing.enabled", "true")
                .withProperty("management.prometheus.metrics.export.enabled", "true");
    }
}
