package com.ai_powered_code_editor.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ai_powered_code_editor.config.JwtProperties;
import com.ai_powered_code_editor.dto.AuthTokens;
import com.ai_powered_code_editor.dto.request.UserLoginRequest;
import com.ai_powered_code_editor.dto.response.UserResponse;
import com.ai_powered_code_editor.entity.RefreshToken;
import com.ai_powered_code_editor.entity.User;
import com.ai_powered_code_editor.exception.RefreshReplayException;
import com.ai_powered_code_editor.repository.RefreshTokenRepository;
import com.ai_powered_code_editor.repository.UserRepository;
import com.ai_powered_code_editor.security.JwtService;
import com.ai_powered_code_editor.security.LoginRateLimiter;
import com.ai_powered_code_editor.security.RefreshSecrets;
import com.ai_powered_code_editor.security.TokenBlacklistService;
import com.ai_powered_code_editor.service.AuthService;
import com.ai_powered_code_editor.util.Validation;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log =
            LoggerFactory.getLogger(AuthServiceImpl.class);

    private final AuthenticationManager authenticationManager;

    private final UserRepository userRepository;

    private final RefreshTokenRepository refreshTokenRepository;

    private final JwtService jwtService;

    private final RefreshSecrets secrets;

    private final TokenBlacklistService blacklistService;

    private final JwtProperties properties;

    private final LoginRateLimiter loginRateLimiter;

    private final Validation validation;

    @Autowired
    public AuthServiceImpl(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            RefreshSecrets secrets,
            TokenBlacklistService blacklistService,
            JwtProperties properties,
            LoginRateLimiter loginRateLimiter,
            Validation validation) {

        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.secrets = secrets;
        this.blacklistService = blacklistService;
        this.properties = properties;
        this.loginRateLimiter = loginRateLimiter;
        this.validation = validation;
    }

    // =====================================================
    // LOGIN
    // =====================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AuthTokens login(UserLoginRequest request)
            throws Exception {

        log.debug("Login request received");

        // 1. Apply Bucket4j rate limiting before validation.
        if (request != null) {

            loginRateLimiter.check(request.email());
        }

        // 2. Validate client input using custom Validation.
        validation.validateLogin(request);

        // 3. Normalize the customer's email.
        String email = request.email()
                .strip()
                .toLowerCase(Locale.ROOT);

        // 4. Acquire a pessimistic write lock.
        var lockedUser = userRepository.lockByEmail(email);

        // 5. Authenticate credentials.
        try {

            authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken
                            .unauthenticated(
                                    email,
                                    request.password()
                            )
            );

        } catch (AuthenticationException exception) {

            log.warn("Login authentication rejected");

            throw new BadCredentialsException(
                    "Invalid credentials"
            );
        }

        // 6. Retrieve authenticated user.
        User user = lockedUser.orElseThrow(
                () -> new BadCredentialsException(
                        "Invalid credentials"
                )
        );

        if (!user.isEnabled()) {

            log.warn("Login rejected for disabled account");

            throw new BadCredentialsException(
                    "Invalid credentials"
            );
        }

        // 7. Generate a new refresh token family.
        UUID family = UUID.randomUUID();

        if (blacklistService.isFamilyRevoked(family)) {

            throw invalid();
        }

        // 8. Calculate refresh token expiration.
        Instant familyExpiry = Instant.now()
                .plus(properties.refreshTtl());

        // 9. Generate access and refresh tokens.
        AuthTokens tokens = issue(
                user,
                family,
                familyExpiry
        );

        log.info("Login authenticated; session issuance prepared");

        return tokens;
    }

    // =====================================================
    // REFRESH TOKEN ROTATION
    // =====================================================

    @Override
    @Transactional(
            rollbackFor = Exception.class,
            noRollbackFor = RefreshReplayException.class
    )
    public AuthTokens refresh(String rawCookie)
            throws Exception {

        log.debug("Refresh token rotation requested");

        String hash = secrets.hash(rawCookie);

        // Retrieve the owner of the refresh token.
        UUID owner = refreshTokenRepository
                .findOwnerId(hash)
                .orElseThrow(this::invalid);

        // Acquire user lock.
        User user = userRepository
                .lockById(owner)
                .orElseThrow(this::invalid);

        // Retrieve existing refresh token.
        RefreshToken existing = refreshTokenRepository
                .findByTokenHash(hash)
                .orElseThrow(this::invalid);

        Instant now = Instant.now();

        // Validate account status and token expiration.
        if (!user.isEnabled()
                || !existing.getExpiresAt().isAfter(now)) {

            log.warn("Refresh rejected: invalid or expired session");

            throw invalid();
        }

        UUID family = existing.getFamilyId();

        // Reject legacy seven-day sessions, even if a token was rotated recently.
        // Every new login has a fixed 15-minute family expiry; refresh never extends it.
        Instant familyCreatedAt = refreshTokenRepository
                .findFamilyCreatedAt(owner, family).orElseThrow(this::invalid);
        if (existing.getExpiresAt().isAfter(familyCreatedAt.plus(properties.refreshTtl()))) {
            log.warn("Refresh rejected: legacy session exceeds maximum lifetime");
            throw invalid();
        }

        // Verify whether the session family is blacklisted.
        if (blacklistService.isFamilyRevoked(family)) {

            log.warn("Refresh rejected: revoked session family");

            throw invalid();
        }

        // Detect refresh token replay.
        if (existing.getRevokedAt() != null) {

            revokeFamily(
                    owner,
                    family,
                    existing.getExpiresAt()
            );

            log.warn(
                    "Refresh token replay detected; session family revoked"
            );

            throw new RefreshReplayException();
        }

        // Revoke the previously used refresh token.
        existing.setRevokedAt(now);

        // Issue new tokens within the same family.
        AuthTokens result = issue(
                user,
                family,
                existing.getExpiresAt()
        );

        log.debug("Refresh token rotation prepared successfully");

        return result;
    }

    // =====================================================
    // LOGOUT AND REDIS BLACKLISTING
    // =====================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void logout(Jwt jwt, String rawCookie)
            throws Exception {

        log.debug("Logout request received");

        if (jwt != null) {

            // Logout using a valid access token.
            UUID owner = UUID.fromString(
                    jwt.getSubject()
            );

            UUID family = UUID.fromString(
                    jwt.getClaimAsString("sid")
            );

            userRepository.lockById(owner)
                    .orElseThrow(this::invalid);

            // Revoke the entire refresh token family.
            revokeFamily(
                    owner,
                    family,
                    Instant.now().plus(
                            properties.refreshTtl()
                    )
            );

            // Blacklist the current JWT access token.
            blacklistService.blacklistToken(
                    UUID.fromString(jwt.getId()),
                    jwt.getExpiresAt()
            );

            log.debug("JWT access token blacklisted in Redis");

        } else {

            // Logout using refresh cookie when access JWT
            // has already expired.

            String hash = secrets.hash(rawCookie);

            UUID owner = refreshTokenRepository
                    .findOwnerId(hash)
                    .orElseThrow(this::invalid);

            userRepository.lockById(owner)
                    .orElseThrow(this::invalid);

            RefreshToken token = refreshTokenRepository
                    .findByTokenHash(hash)
                    .orElseThrow(this::invalid);

            revokeFamily(
                    owner,
                    token.getFamilyId(),
                    Instant.now().plus(
                            properties.refreshTtl()
                    )
            );
        }

        log.info("Logout revocation prepared successfully");
    }

    // =====================================================
    // TOKEN GENERATION
    // =====================================================

    @Override
    public AuthTokens issue(
            User user,
            UUID family,
            Instant expiresAt) throws Exception {

        // Generate a cryptographically secure refresh token.
        String raw = secrets.generate();

        RefreshToken token = new RefreshToken();

        token.setUser(user);
        token.setTokenHash(secrets.hash(raw));
        token.setFamilyId(family);
        token.setExpiresAt(expiresAt);

        // Persist only the refresh token hash.
        refreshTokenRepository.save(token);

        // Generate the JWT access token.
        Jwt access = jwtService.issue(
                user.getId(),
                family,
                expiresAt
        );

        long seconds = Duration.between(
                Instant.now(),
                access.getExpiresAt()
        ).getSeconds();

        UserResponse profile = new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );

        log.debug("Access and refresh token issuance prepared");

        return new AuthTokens(
                access.getTokenValue(),
                Math.max(0, seconds),
                raw,
                expiresAt,
                profile
        );
    }

    // =====================================================
    // SESSION FAMILY REVOCATION
    // =====================================================

    private void revokeFamily(
            UUID owner,
            UUID family,
            Instant deadline) {

        // First revoke the session family in Redis.
        blacklistService.revokeFamily(
                family,
                deadline
        );

        // Then revoke database refresh tokens.
        refreshTokenRepository.revokeFamily(
                owner,
                family,
                Instant.now()
        );

        log.debug("Session family revocation prepared");
    }

    // =====================================================
    // INVALID SESSION EXCEPTION
    // =====================================================

    @Override
    public BadCredentialsException invalid() {

        return new BadCredentialsException(
                "Invalid session"
        );
    }
}