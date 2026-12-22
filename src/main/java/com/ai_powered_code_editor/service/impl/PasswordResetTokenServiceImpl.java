package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.MessageResponse;
import com.ai_powered_code_editor.security.PasswordRecoveryRateLimiter;
import com.ai_powered_code_editor.service.PasswordResetTokenService;
import com.ai_powered_code_editor.service.support.PasswordRecoveryStore;
import com.ai_powered_code_editor.util.Validation;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetTokenServiceImpl implements PasswordResetTokenService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetTokenServiceImpl.class);
    private static final String GENERIC = "If an eligible account exists, reset instructions will be sent.";
    private final PasswordRecoveryStore store;
    private final PasswordRecoveryRateLimiter limiter;
    private final Validation validation;

    public PasswordResetTokenServiceImpl(PasswordRecoveryStore store,
                                         PasswordRecoveryRateLimiter limiter, Validation validation) {
        this.store = store;
        this.limiter = limiter;
        this.validation = validation;
    }

    @Override
    public MessageResponse forgotPassword(ForgotPasswordRequest request, String remoteAddress) {
        limiter.checkForgotIp(remoteAddress);
        validation.validateForgotPassword(request);
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (limiter.allowEmail(email)) store.enqueue(email);
        log.debug("Password recovery request processed"); // No account existence or email in logs.
        return new MessageResponse(GENERIC);
    }

    @Override
    public MessageResponse resetPassword(ResetPasswordRequest request, String remoteAddress) {
        limiter.checkResetIp(remoteAddress);
        validation.validateResetPassword(request);
        store.consume(request.token(), request.newPassword());
        log.info("Password reset committed; active sessions revoked");
        return new MessageResponse("Password reset successful. Sign in again.");
    }
}
