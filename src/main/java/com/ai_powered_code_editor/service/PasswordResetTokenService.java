package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.ForgotPasswordRequest;
import com.ai_powered_code_editor.dto.request.ResetPasswordRequest;
import com.ai_powered_code_editor.dto.response.MessageResponse;

public interface PasswordResetTokenService {
    MessageResponse forgotPassword(ForgotPasswordRequest request, String remoteAddress);
    MessageResponse resetPassword(ResetPasswordRequest request, String remoteAddress);
}
