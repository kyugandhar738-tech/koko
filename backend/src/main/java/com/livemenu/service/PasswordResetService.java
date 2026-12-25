package com.livemenu.service;

import com.livemenu.config.LiveMenuProperties;
import com.livemenu.domain.Owner;
import com.livemenu.domain.PasswordResetToken;
import com.livemenu.repository.OwnerRepository;
import com.livemenu.repository.PasswordResetTokenRepository;
import com.livemenu.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long EXPIRY_MINUTES = 15;

    private final OwnerRepository ownerRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String appBaseUrl;
    private final String smtpHost;
    private final String smtpUsername;

    public PasswordResetService(OwnerRepository ownerRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                JavaMailSender mailSender,
                                LiveMenuProperties properties,
                                @Value("${spring.mail.host:}") String smtpHost,
                                @Value("${spring.mail.username:}") String smtpUsername) {
        this.ownerRepository = ownerRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        String base = properties.appBaseUrl();
        this.appBaseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
    }

    @Transactional
    public void requestReset(String emailInput) {
        String email = emailInput.trim().toLowerCase(Locale.ROOT);
        ownerRepository.findByEmailIgnoreCase(email).ifPresent(owner -> {
            byte[] randomBytes = new byte[32];
            RANDOM.nextBytes(randomBytes);
            String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            String tokenHash = sha256Hex(rawToken);

            Instant expiresAt = Instant.now().plus(EXPIRY_MINUTES, ChronoUnit.MINUTES);
            tokenRepository.save(new PasswordResetToken(UUID.randomUUID(), owner.getId(), tokenHash, expiresAt));

            String resetLink = appBaseUrl + "/owner/reset-password?token=" + rawToken;
            sendResetEmail(owner.getEmail(), resetLink);
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String password, String confirmPassword) {
        if (!password.equals(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }

        String tokenHash = sha256Hex(rawToken.trim());
        Instant now = Instant.now();

        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Reset link is invalid or has expired"));

        if (resetToken.getUsedAt() != null || !resetToken.getExpiresAt().isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reset link is invalid or has expired");
        }

        Owner owner = ownerRepository.findById(resetToken.getOwnerId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Reset link is invalid or has expired"));

        owner.setPasswordHash(passwordEncoder.encode(password));
        owner.setTokenVersion(owner.getTokenVersion() + 1);
        ownerRepository.save(owner);

        // Invalidate this token and all other unused reset tokens for this owner
        tokenRepository.invalidateAllUnusedForOwner(owner.getId(), now);
    }

    private void sendResetEmail(String toEmail, String resetLink) {
        if (smtpHost == null || smtpHost.isBlank() || smtpUsername == null || smtpUsername.isBlank()) {
            log.warn("SMTP is not configured; skipping password reset email delivery");
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(smtpUsername);
            msg.setTo(toEmail);
            msg.setSubject("LiveMenu Password Reset");
            msg.setText("You requested a password reset for your LiveMenu owner account.\n\n"
                    + "Click the link below to set a new password (valid for 15 minutes, single use):\n"
                    + resetLink + "\n\n"
                    + "If you did not request this, you can safely ignore this email.");
            mailSender.send(msg);
        } catch (MailException ex) {
            log.error("Failed to send password reset email", ex);
        }
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
