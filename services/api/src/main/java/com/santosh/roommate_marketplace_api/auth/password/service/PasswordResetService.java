package com.santosh.roommate_marketplace_api.auth.password.service;

import com.santosh.roommate_marketplace_api.auth.email.service.EmailSenderService;
import com.santosh.roommate_marketplace_api.auth.password.dto.PasswordResetResponse;
import com.santosh.roommate_marketplace_api.auth.password.entity.PasswordResetToken;
import com.santosh.roommate_marketplace_api.auth.password.repository.PasswordResetTokenRepository;
import com.santosh.roommate_marketplace_api.auth.repository.RefreshTokenRepository;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int TOKEN_BYTES = 64;
    static final String GENERIC_REQUEST_MESSAGE =
            "If an account exists for this email, a password reset link has been sent.";
    static final String INVALID_TOKEN_MESSAGE = "Invalid or expired password reset token";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailSenderService emailSenderService;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String frontendUrl;
    private final long tokenMinutes;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            RefreshTokenRepository refreshTokenRepository,
            EmailSenderService emailSenderService,
            PasswordEncoder passwordEncoder,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
            @Value("${password-reset.token-minutes:30}") long tokenMinutes
    ) {
        if (tokenMinutes <= 0) {
            throw new IllegalStateException("password-reset.token-minutes must be greater than zero");
        }
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailSenderService = emailSenderService;
        this.passwordEncoder = passwordEncoder;
        this.frontendUrl = frontendUrl;
        this.tokenMinutes = tokenMinutes;
    }

    /** Always returns the same message so callers cannot learn whether an email is registered. */
    @Transactional
    public PasswordResetResponse requestReset(String email) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        Optional<User> user = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (user.isPresent()) {
            try {
                createAndSendToken(user.get());
            } catch (RuntimeException ex) {
                // Swallowed on purpose: a failure must not reveal that the account exists.
                log.warn("Could not send password reset email", ex);
            }
        }
        return new PasswordResetResponse(GENERIC_REQUEST_MESSAGE);
    }

    @Transactional
    public PasswordResetResponse resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = tokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new BadRequestException(INVALID_TOKEN_MESSAGE));
        if (!token.isActive()) {
            throw new BadRequestException(INVALID_TOKEN_MESSAGE);
        }

        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.markUsed();
        tokenRepository.findByUserAndUsedAtIsNull(user).forEach(PasswordResetToken::markUsed);
        refreshTokenRepository.deleteAllByUser(user);
        return new PasswordResetResponse("Password updated. Please sign in with your new password.");
    }

    String hash(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            throw new BadRequestException(INVALID_TOKEN_MESSAGE);
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashedBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hashedBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private void createAndSendToken(User user) {
        tokenRepository.findByUserAndUsedAtIsNull(user).forEach(PasswordResetToken::markUsed);

        String rawToken = generateSecureToken();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(hash(rawToken));
        token.setExpiresAt(LocalDateTime.now().plusMinutes(tokenMinutes));
        tokenRepository.save(token);

        String link = UriComponentsBuilder
                .fromHttpUrl(frontendUrl)
                .path("/reset-password")
                .queryParam("token", rawToken)
                .toUriString();

        String name = StringUtils.hasText(user.getFirstName()) ? user.getFirstName().trim() : "there";
        String body = """
                Hi %s,

                We received a request to reset your Cribby password. Open this link to choose a new one:

                %s

                This link expires in %d minutes and can be used once.
                If you did not request this, you can ignore this email.
                """.formatted(name, link, tokenMinutes);

        emailSenderService.sendPlainTextEmail(user.getEmail(), "Reset your Cribby password", body);
    }

    private String generateSecureToken() {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }
}
