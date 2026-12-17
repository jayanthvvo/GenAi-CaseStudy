package com.example.demo.service;

import com.example.demo.exception.BadRequestException;
import com.example.demo.model.VerificationCode;
import com.example.demo.model.VerificationPurpose;
import com.example.demo.repository.VerificationCodeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class VerificationCodeService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final VerificationCodeRepository verificationCodeRepository;
    private final VerificationAttemptService attemptService;
    private final EmailService emailService;
    private final int expirationMinutes;
    private final int maxAttempts;
    private final int resendCooldownSeconds;

    public VerificationCodeService(
            VerificationCodeRepository verificationCodeRepository,
            VerificationAttemptService attemptService,
            EmailService emailService,
            @Value("${app.verification.code-expiration-minutes:10}") int expirationMinutes,
            @Value("${app.verification.max-attempts:5}") int maxAttempts,
            @Value("${app.verification.resend-cooldown-seconds:30}") int resendCooldownSeconds) {
        this.verificationCodeRepository = verificationCodeRepository;
        this.attemptService = attemptService;
        this.emailService = emailService;
        this.expirationMinutes = expirationMinutes;
        this.maxAttempts = maxAttempts;
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    @Transactional
    public void issueAndSendRegistrationCode(String email, String fullName, boolean enforceCooldown) {
        String rawCode = createCode(email, VerificationPurpose.REGISTRATION, enforceCooldown);
        emailService.sendRegistrationVerificationCode(normalizeEmail(email), fullName, rawCode);
    }

    @Transactional
    public void issueAndSendPasswordResetCode(String email, String fullName) {
        String rawCode = createCode(email, VerificationPurpose.PASSWORD_RESET, true);
        emailService.sendPasswordResetCode(normalizeEmail(email), fullName, rawCode);
    }

    private String createCode(String rawEmail, VerificationPurpose purpose, boolean enforceCooldown) {
        String email = normalizeEmail(rawEmail);

        if (enforceCooldown && resendCooldownSeconds > 0) {
            Optional<VerificationCode> latestOpt = verificationCodeRepository
                    .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, purpose);
            if (latestOpt.isPresent()) {
                VerificationCode latest = latestOpt.get();
                if (!Boolean.TRUE.equals(latest.getUsed()) && latest.getCreatedAt() != null) {
                    long elapsedSeconds = Duration.between(latest.getCreatedAt(), Instant.now()).getSeconds();
                    if (elapsedSeconds < resendCooldownSeconds) {
                        long waitSeconds = resendCooldownSeconds - elapsedSeconds;
                        throw new BadRequestException("Please wait " + waitSeconds + " seconds before requesting another verification code.");
                    }
                }
            }
        }

        // Invalidate previous active codes for the same email & purpose
        List<VerificationCode> existingActive = verificationCodeRepository
                .findByEmailIgnoreCaseAndPurposeAndUsedFalse(email, purpose);
        for (VerificationCode active : existingActive) {
            active.setUsed(true);
        }
        if (!existingActive.isEmpty()) {
            verificationCodeRepository.saveAll(existingActive);
        }

        String rawCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        String codeHash = hashCode(email, purpose, rawCode);
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(expirationMinutes));

        VerificationCode verificationCode = new VerificationCode(email, purpose, codeHash, expiresAt);
        verificationCodeRepository.save(verificationCode);
        return rawCode;
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void verifyAndConsume(String rawEmail, VerificationPurpose purpose, String rawCode) {
        String email = normalizeEmail(rawEmail);
        String trimmedCode = rawCode != null ? rawCode.trim() : "";

        VerificationCode latest = verificationCodeRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, purpose)
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification code. Please request a new code."));

        if (Boolean.TRUE.equals(latest.getUsed())) {
            throw new BadRequestException("This verification code has already been used or invalidated. Please request a new code.");
        }

        if (latest.getExpiresAt().isBefore(Instant.now())) {
            latest.setUsed(true);
            verificationCodeRepository.save(latest);
            throw new BadRequestException("Verification code has expired. Please request a new code.");
        }

        int currentAttempts = latest.getAttempts() != null ? latest.getAttempts() : 0;
        if (currentAttempts >= maxAttempts) {
            attemptService.recordFailedAttempt(latest.getId(), maxAttempts);
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new code.");
        }

        String candidateHash = hashCode(email, purpose, trimmedCode);
        if (!MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                latest.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            int nextAttempts = attemptService.recordFailedAttempt(latest.getId(), maxAttempts);
            int remaining = Math.max(0, maxAttempts - nextAttempts);
            if (remaining == 0) {
                throw new BadRequestException("Invalid verification code. Too many failed attempts; please request a new code.");
            }
            throw new BadRequestException("Invalid verification code. " + remaining + " attempt(s) remaining.");
        }

        latest.setUsed(true);
        verificationCodeRepository.save(latest);
    }

    private String normalizeEmail(String email) {
        return email != null ? email.toLowerCase().trim() : "";
    }

    private String hashCode(String email, VerificationPurpose purpose, String rawCode) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String material = email + ":" + purpose.name() + ":" + rawCode;
            byte[] encoded = digest.digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
