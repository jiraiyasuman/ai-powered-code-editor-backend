package com.ai_powered_code_editor.service.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.password-reset.worker-enabled", havingValue = "true", matchIfMissing = true)
public class PasswordRecoveryWorker {
    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryWorker.class);
    private final PasswordRecoveryStore store;
    private final PasswordRecoveryMailer mailer;

    public PasswordRecoveryWorker(PasswordRecoveryStore store, PasswordRecoveryMailer mailer) {
        this.store = store; this.mailer = mailer;
    }

    @Scheduled(fixedDelayString = "${app.password-reset.poll-delay-ms:2000}", scheduler = "passwordRecoveryScheduler")
    public void poll() {
        try {
            for (int i = 0; i < 10 && store.prepareNext(); i++) { /* bounded work */ }
        } catch (RuntimeException ex) {
            log.error("Recovery request processing failed: {}", ex.getClass().getSimpleName());
        }
        try {
            for (int i = 0; i < 4; i++) {
                var next = store.claimNext();
                if (next.isEmpty()) break;
                var claim = next.get();
                try {
                    mailer.send(claim);
                } catch (RuntimeException ex) {
                    log.warn("Recovery mail attempt failed; attempt={}, type={}",
                            claim.attempts(), ex.getClass().getSimpleName());
                    store.markFailed(claim);
                    continue;
                }
                store.markSent(claim);
                log.debug("Recovery mail task completed");
            }
            store.cleanup();
        } catch (RuntimeException ex) {
            log.error("Recovery outbox worker failed: {}", ex.getClass().getSimpleName());
        }
    }
}
