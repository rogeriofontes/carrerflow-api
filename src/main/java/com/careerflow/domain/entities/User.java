package com.careerflow.domain.entities;

import org.hibernate.annotations.DynamicUpdate;
import com.careerflow.domain.entities.base.BaseEntity;
import com.careerflow.domain.valueobjects.Role;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@DynamicUpdate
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

    /** Embedded in every JWT; bumping it revokes all tokens issued before. */
    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private int tokenVersion = 0;

    /** Version of the terms of use / privacy policy the user accepted (LGPD consent). */
    @Column(name = "terms_accepted_version", length = 20)
    private String termsAcceptedVersion;

    @Column(name = "terms_accepted_at")
    private LocalDateTime termsAcceptedAt;

    /** Set when the account was anonymized at the holder's request. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public void acceptTerms(String version) {
        this.termsAcceptedVersion = version;
        this.termsAcceptedAt = LocalDateTime.now();
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        this.tokenVersion++;
    }

    public boolean isTokenRevoked(Integer tokenVersionClaim) {
        return tokenVersionClaim == null || tokenVersionClaim != tokenVersion;
    }

    /** Concurrent writes of the same row fail with 409 instead of silently overwriting each other. */
    @Version
    private Long version;
}
