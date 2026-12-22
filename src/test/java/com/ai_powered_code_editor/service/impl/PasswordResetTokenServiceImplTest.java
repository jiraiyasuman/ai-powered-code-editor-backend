package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.dto.request.ForgotPasswordRequest;
import com.ai_powered_code_editor.dto.request.ResetPasswordRequest;
import com.ai_powered_code_editor.security.PasswordRecoveryRateLimiter;
import com.ai_powered_code_editor.service.support.PasswordRecoveryStore;
import com.ai_powered_code_editor.util.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordResetTokenServiceImplTest {
    private final PasswordRecoveryStore store = mock(PasswordRecoveryStore.class);
    private final PasswordRecoveryRateLimiter limiter = mock(PasswordRecoveryRateLimiter.class);
    private final Validation validation = mock(Validation.class);
    private final PasswordResetTokenServiceImpl service =
            new PasswordResetTokenServiceImpl(store, limiter, validation);

    @Test void emailQuotaSuppressionReturnsSameMessage() {
        var request = new ForgotPasswordRequest("USER@example.com");
        when(limiter.allowEmail("user@example.com")).thenReturn(true, false);
        var admitted = service.forgotPassword(request, "192.0.2.1");
        var suppressed = service.forgotPassword(request, "192.0.2.1");
        assertEquals(admitted, suppressed);
        verify(store, times(1)).enqueue("user@example.com");
    }
    @Test void checkIpThenValidateThenConsume() {
        var request = new ResetPasswordRequest("test-token", "example-password");
        service.resetPassword(request, "192.0.2.1");
        var order = inOrder(limiter, validation, store);
        order.verify(limiter).checkResetIp("192.0.2.1");
        order.verify(validation).validateResetPassword(request);
        order.verify(store).consume(request.token(), request.newPassword());
    }
    @Test void rejectedValidationNeverConsumes() {
        var request = new ResetPasswordRequest("bad-token", "bad");
        doThrow(new IllegalArgumentException()).when(validation).validateResetPassword(request);
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(request, "192.0.2.1"));
        verifyNoInteractions(store);
    }
}
