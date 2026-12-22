package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.cache.ServiceCache;
import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.entity.User;
import com.ai_powered_code_editor.repository.*;
import com.ai_powered_code_editor.service.UserService;
import com.ai_powered_code_editor.service.support.*;
import com.ai_powered_code_editor.util.Validation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import java.util.*;
import java.time.Instant;
import static com.ai_powered_code_editor.service.support.ServiceSupport.*;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository users;
    private final PasswordResetTokenRepository resets;
    private final Validation validation;
    private final PasswordEncoder passwords;
    private final SessionRevoker revoker;
    private final ServiceCache cache;
    @Autowired
    public UserServiceImpl(UserRepository users,PasswordResetTokenRepository resets,Validation validation,
                           PasswordEncoder passwords,SessionRevoker revoker,ServiceCache cache){
        this.users=users;
        this.resets=resets;
        this.validation=validation;
        this.passwords=passwords;
        this.revoker=revoker;
        this.cache=cache;
    }
    @Override 
    @Transactional 
    public UserResponse register(UserRegistrationRequest q){
        validation.validateRegistration(q);
        String email=q.email().strip().toLowerCase(Locale.ROOT);
        if(users.existsByEmail(email))throw conflict("Account cannot be registered");
        User u=new User();u.setName(q.name().strip());u.setEmail(email);u.setPasswordHash(passwords.encode(q.password()));
        // Existing User entity defaults to sole role USER, no client role.
        users.saveAndFlush(u);cache.changed(u.getId());return user(u);
    }
    @Override 
    @Transactional(readOnly=true) 
    public UserResponse getProfile(UUID owner){
        // Profile includes email, enabled and role; no application cache.
        return user(users.findById(owner).filter(User::isEnabled).orElseThrow(ServiceSupport::missing));
    }
    @Override 
    @Transactional 
    public UserResponse updateProfile(UUID owner,UpdateProfileRequest q){
        validation.validateUpdateProfile(q);
        User u=users.lockById(owner).filter(User::isEnabled).orElseThrow(ServiceSupport::missing);
        if(q.email()!=null&&!u.getEmail().equals(q.email().strip().toLowerCase(Locale.ROOT)))
            throw bad("Email changes require a separate verified-email flow");
        if(q.name()!=null)u.setName(q.name().strip());
        users.saveAndFlush(u);cache.changed(owner);return user(u);
    }
    @Override 
    @Transactional
    public MessageResponse changePassword(UUID owner,ChangePasswordRequest q){
        validation.validateChangePassword(q);
        User u=users.lockById(owner).filter(User::isEnabled).orElseThrow(ServiceSupport::missing);
        if(!passwords.matches(q.currentPassword(),u.getPasswordHash()))throw new BadCredentialsException("Invalid credentials");
        revoker.revokeAll(owner);
        u.setPasswordHash(passwords.encode(q.newPassword()));resets.invalidateUnusedTokens(owner,Instant.now());
        cache.changed(owner);return new MessageResponse("Password changed. Sign in again.");
    }
}
