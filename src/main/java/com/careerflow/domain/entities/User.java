package com.careerflow.domain.entities;

import com.careerflow.domain.entities.base.BaseEntity;
import com.careerflow.domain.valueobjects.Role;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        this.passwordChangedAt = Instant.now();
    }

    /** Tokens carry second precision; anything issued before the last password change is revoked. */
    public boolean isTokenRevoked(Instant tokenIssuedAt) {
        return passwordChangedAt != null
                && tokenIssuedAt.isBefore(passwordChangedAt.truncatedTo(ChronoUnit.SECONDS));
    }
}
