package com.careerflow.application.services;

import com.careerflow.domain.entities.PasswordResetToken;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.events.EmailRequestedEvent;
import com.careerflow.domain.repositories.PasswordResetTokenRepository;
import com.careerflow.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Forgot/reset password. The request never reveals whether the e-mail exists; a successful reset
 * revokes every access and refresh token of the user (new login required).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${careerflow.password-reset.token-ttl-minutes:30}")
    private long tokenTtlMinutes;

    @Value("${careerflow.password-reset.cooldown-seconds:60}")
    private long cooldownSeconds;

    @Value("${careerflow.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    public void requestReset(String email) {
        userRepository.findByEmail(email.trim())
                .filter(User::isActive)
                .filter(u -> userRepository.lockById(u.getId()) > 0)
                .filter(u -> !tokenRepository.existsByUserIdAndCreatedDateAfter(
                        u.getId(), LocalDateTime.now().minusSeconds(cooldownSeconds)))
                .ifPresent(this::issueToken);
    }

    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(hash(token))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .filter(t -> t.getUser().isActive())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset token"));
        UUID userId = resetToken.getUser().getId();
        // Serialize resets of the same user so concurrent links cannot deadlock on each other's token rows.
        userRepository.lockById(userId);
        if (tokenRepository.markUsed(resetToken.getId(), LocalDateTime.now()) == 0) {
            throw new IllegalArgumentException("Invalid or expired reset token");
        }
        tokenRepository.invalidateAll(userId, LocalDateTime.now());
        userRepository.updatePasswordAndRevokeTokens(userId, passwordEncoder.encode(newPassword));
    }

    private void issueToken(User user) {
        // Earlier links stay valid (an anonymous request must not revoke them); a successful reset consumes all.
        LocalDateTime now = LocalDateTime.now();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenRepository.save(PasswordResetToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .expiresAt(now.plusMinutes(tokenTtlMinutes))
                .build());
        String link = frontendUrl + "/reset-password?token=" + token;
        eventPublisher.publishEvent(new EmailRequestedEvent(user.getEmail(), "[CareerFlow] Redefinição de senha",
                "Olá, " + user.getName() + ".\n\nPara redefinir sua senha, acesse: " + link
                        + "\n\nO link vale por " + tokenTtlMinutes + " minutos e só pode ser usado uma vez."
                        + " Se você não pediu, ignore este e-mail."));
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
