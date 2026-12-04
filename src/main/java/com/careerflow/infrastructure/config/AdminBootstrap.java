package com.careerflow.infrastructure.config;

import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Creates the root ADMIN on startup when no admin exists yet, using careerflow.admin.* settings.
 * If a user with that email already exists, it is promoted to ADMIN and its password reset to the configured one.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${careerflow.admin.email:}")
    private String email;

    @Value("${careerflow.admin.password:}")
    private String password;

    @Value("${careerflow.admin.name:Administrador}")
    private String name;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.countByRoleAndActiveTrue(Role.ADMIN) > 0) {
            return;
        }
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("No ADMIN user exists. Set ADMIN_EMAIL and ADMIN_PASSWORD to create the root admin.");
            return;
        }

        User admin = userRepository.findByEmail(email)
                .orElseGet(() -> User.builder()
                        .name(name)
                        .email(email)
                        .password(passwordEncoder.encode(password))
                        .build());
        admin.changePassword(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);
        log.info("Root admin ready: {}", email);
    }
}
