package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.security.RecoveryTokenCipher;
import java.net.URI;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PasswordRecoveryMailer {
    private final GoogleMailClient sender;
    private final RecoveryTokenCipher cipher;
    private final URI frontend;
    private final String from;

    public PasswordRecoveryMailer(GoogleMailClient sender, RecoveryTokenCipher cipher,
            @Value("${app.password-reset.frontend-url}") String frontend,
            @Value("${app.password-reset.from}") String from,
            @Value("${app.password-reset.allow-local-http:false}") boolean allowLocalHttp) {
        this.sender = sender; this.cipher = cipher; this.frontend = URI.create(frontend); this.from = from;
        String host = this.frontend.getHost();
        boolean loopback = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
        boolean approvedScheme = "https".equalsIgnoreCase(this.frontend.getScheme())
                || (allowLocalHttp && loopback && "http".equalsIgnoreCase(this.frontend.getScheme()));
        if (!approvedScheme || host == null || host.toLowerCase(java.util.Locale.ROOT).endsWith(".example")
                || this.frontend.getRawQuery() != null || this.frontend.getRawFragment() != null
                || this.frontend.getRawUserInfo() != null || from.isBlank()) {
            throw new IllegalArgumentException("An approved HTTPS reset page and sender are required (loopback HTTP requires explicit local opt-in)");
        }
    }

    public void send(PasswordRecoveryStore.MailClaim claim) {
        if (!claim.expiresAt().isAfter(Instant.now())) return;
        String raw = cipher.decrypt(claim.tokenId(), claim.encryptedToken());
        // Fragment is not included in HTTP request paths or normal referrer headers.
        String link = frontend.toASCIIString() + "#token=" + raw;
        sender.send(from, claim.recipient(), "AI Code Review Assistant — Reset your password",
                "A password reset was requested for your account.\n\n"
                + "Open this single-use link to choose a new password:\n" + link
                + "\n\nIf you did not request this, ignore this email. "
                + "Your password remains unchanged until you complete the reset.\n"
                + "Never share this link.");
    }
}
