package com.careerflow.infrastructure.security;

import com.careerflow.domain.entities.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Component
@Slf4j
public class JwtTokenProvider {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_VERSION = "ver";
    private static final String ACCESS_TOKEN = "access";
    private static final String REFRESH_TOKEN = "refresh";

    private final SecretKey key;
    private final long accessTokenExpirationMs;
    private final long refreshTokenExpirationMs;

    public JwtTokenProvider(
            @Value("${careerflow.jwt.secret}") String secret,
            @Value("${careerflow.jwt.expiration-ms}") long accessTokenExpirationMs,
            @Value("${careerflow.jwt.refresh-expiration-ms}") long refreshTokenExpirationMs) {
        this.key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
    }

    public String generateAccessToken(User user) {
        return generateToken(user, accessTokenExpirationMs, ACCESS_TOKEN);
    }

    public String generateRefreshToken(User user) {
        return generateToken(user, refreshTokenExpirationMs, REFRESH_TOKEN);
    }

    public boolean isAccessToken(String token) {
        return ACCESS_TOKEN.equals(parseClaims(token).get(CLAIM_TYPE, String.class));
    }

    public Integer getTokenVersion(String token) {
        return parseClaims(token).get(CLAIM_VERSION, Integer.class);
    }

    public record TokenSubject(UUID userId, Integer tokenVersion) {
    }

    /** Returns the subject of a valid refresh token, or empty if the token is invalid, expired or not a refresh token. */
    public Optional<TokenSubject> parseRefreshToken(String token) {
        try {
            Claims claims = parseClaims(token);
            if (!REFRESH_TOKEN.equals(claims.get(CLAIM_TYPE, String.class))) {
                return Optional.empty();
            }
            return Optional.of(new TokenSubject(UUID.fromString(claims.getSubject()), claims.get(CLAIM_VERSION, Integer.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public Long getAccessTokenExpirationMs() {
        return accessTokenExpirationMs;
    }

    private String generateToken(User user, long expirationMs, String type) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim(CLAIM_TYPE, type)
                .claim(CLAIM_VERSION, user.getTokenVersion())
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    public UUID getUserIdFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return UUID.fromString(claims.getSubject());
    }

    public SecretKey getKey() {
        return key;
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            return false;
        }
    }
}
