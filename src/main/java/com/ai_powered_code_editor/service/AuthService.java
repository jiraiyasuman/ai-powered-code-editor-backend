package com.ai_powered_code_editor.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

import com.ai_powered_code_editor.dto.AuthTokens;
import com.ai_powered_code_editor.dto.request.UserLoginRequest;
import com.ai_powered_code_editor.entity.User;

public interface AuthService {

	
	public AuthTokens login(UserLoginRequest request)throws Exception;

	public AuthTokens refresh(String rawCookies)throws Exception;
	
	public void logout(Jwt jwt,String rawCookie)throws Exception;
	
	AuthTokens issue(User user,UUID family,Instant expiresAt)throws Exception;
	
	BadCredentialsException invalid()throws Exception;
	
}
