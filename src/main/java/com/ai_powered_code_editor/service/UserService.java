package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import java.util.UUID;

public interface UserService {
    UserResponse register(UserRegistrationRequest request);
    UserResponse getProfile(UUID owner);
    UserResponse updateProfile(UUID owner,UpdateProfileRequest request);
    MessageResponse changePassword(UUID owner,ChangePasswordRequest request);
}
