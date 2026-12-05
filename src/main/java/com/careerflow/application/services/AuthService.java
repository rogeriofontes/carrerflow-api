package com.careerflow.application.services;

import com.careerflow.application.exceptions.InvalidTokenException;
import com.careerflow.application.dto.*;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import com.careerflow.infrastructure.security.JwtTokenProvider;
import com.careerflow.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final Set<Role> SELF_ASSIGNABLE_ROLES = Set.of(Role.STUDENT, Role.COMPANY);

    private final AuthenticationManager authenticationManager;
    private final com.careerflow.infrastructure.observability.BusinessMetrics businessMetrics;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${careerflow.legal.terms-version:1.0}")
    private String termsVersion;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already registered");
        }

        User user = User.builder()
                .name(request.name())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(resolveSelfAssignedRole(request.role()))
                .build();
        user.acceptTerms(termsVersion);

        user = userRepository.save(user);
        businessMetrics.userRegistered(user.getRole());
        log.info("User registered: {}", user.getEmail());


        return issueTokens(user);
    }

    public AuthResponse login(AuthRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = principal.user();


        log.info("User logged in: {}", user.getEmail());

        return issueTokens(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(String refreshToken) {
        User user = jwtTokenProvider.parseRefreshToken(refreshToken)
                .flatMap(subject -> userRepository.findById(subject.userId())
                        .filter(u -> !u.isTokenRevoked(subject.tokenVersion())))
                .filter(User::isActive)
                .orElseThrow(() -> new InvalidTokenException("Invalid or expired refresh token"));
        return issueTokens(user);
    }

    private AuthResponse issueTokens(User user) {
        return new AuthResponse(
                jwtTokenProvider.generateAccessToken(user),
                jwtTokenProvider.generateRefreshToken(user),
                jwtTokenProvider.getAccessTokenExpirationMs(),
                toUserResponse(user)
        );
    }

    private Role resolveSelfAssignedRole(Role requested) {
        if (requested == null) {
            return Role.STUDENT;
        }
        if (!SELF_ASSIGNABLE_ROLES.contains(requested)) {
            throw new IllegalArgumentException("Role " + requested + " cannot be self-assigned");
        }
        return requested;
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedDate(),
                user.getLastModifiedDate()
        );
    }
}
