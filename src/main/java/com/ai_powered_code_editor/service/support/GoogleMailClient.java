package com.ai_powered_code_editor.service.support;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.Properties;
import jakarta.mail.Session;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Sends MIME messages over the Gmail HTTPS API, not a mail server protocol. */
@Component
public class GoogleMailClient {
    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";
    private static final String SEND_URI = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";
    private final RestClient client;
    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;
    private String accessToken;
    private Instant refreshAfter = Instant.EPOCH;

    public GoogleMailClient(@Value("${app.google-mail.client-id}") String clientId,
                            @Value("${app.google-mail.client-secret}") String clientSecret,
                            @Value("${app.google-mail.refresh-token}") String refreshToken,
                            @Value("${app.google-mail.connect-timeout-ms:5000}") long connectMs,
                            @Value("${app.google-mail.read-timeout-ms:10000}") long readMs) {
        if (clientId.isBlank() || clientSecret.isBlank() || refreshToken.isBlank()
                || connectMs < 1000 || connectMs > 10000 || readMs < 1000 || readMs > 15000) {
            throw new IllegalArgumentException("Invalid Google mail credentials or timeout configuration");
        }
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.refreshToken = refreshToken;
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectMs))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(readMs));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    private synchronized String bearer() {
        if (accessToken != null && Instant.now().isBefore(refreshAfter)) return accessToken;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");
        Instant requested = Instant.now();
        JsonNode response;
        try {
            response = client.post().uri(TOKEN_URI)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(JsonNode.class);
        } catch (RuntimeException ex) {
            // Never attach upstream error bodies or OAuth credential data to logs.
            throw new IllegalStateException("Google mail authorization unavailable");
        }
        if (response == null || response.path("access_token").asText("").isBlank()
                || !response.path("token_type").asText("").equalsIgnoreCase("Bearer")
                || response.path("expires_in").asLong(0) <= 0) {
            throw new IllegalStateException("Invalid Google authorization response");
        }
        accessToken = response.path("access_token").asText();
        long validity = response.path("expires_in").asLong();
        refreshAfter = requested.plusSeconds(Math.max(0, validity - 60));
        return accessToken;
    }

    private synchronized void invalidate(String rejectedToken) {
        if (rejectedToken.equals(accessToken)) {
            accessToken = null;
            refreshAfter = Instant.EPOCH;
        }
    }

    public void send(String from, String recipient, String subject, String body) {
        String raw = mime(from, recipient, subject, body);
        String token = bearer();
        try {
            post(raw, token);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() != 401) throw failure();
            // Definitive 401: refresh once. Do not retry ambiguous transport failures here.
            invalidate(token);
            try {
                post(raw, bearer());
            } catch (RuntimeException retryFailure) {
                throw failure();
            }
        } catch (RuntimeException ex) {
            throw failure();
        }
    }

    private void post(String raw, String token) {
        JsonNode result = client.post().uri(SEND_URI)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("raw", raw))
                .retrieve().body(JsonNode.class);
        if (result == null || result.path("id").asText("").isBlank()) throw failure();
    }

    private static String mime(String from, String recipient, String subject, String text) {
        try {
            MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
            message.setFrom(mailbox(from));
            message.setRecipient(Message.RecipientType.TO, mailbox(recipient));
            message.setSubject(subject, StandardCharsets.UTF_8.name());
            message.setText(text, StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());
            message.saveChanges();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            message.writeTo(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to construct Google mail message");
        }
    }

    private static InternetAddress mailbox(String value) throws Exception {
        InternetAddress address = new InternetAddress(value, true);
        address.validate();
        if (address.isGroup() || address.getPersonal() != null || !value.equals(address.getAddress()))
            throw new IllegalArgumentException("A single mailbox is required");
        return address;
    }

    private static IllegalStateException failure() {
        // Existing durable outbox owns retries/backoff; no secrets in exceptions.
        return new IllegalStateException("Google mail delivery unsuccessful");
    }
}
