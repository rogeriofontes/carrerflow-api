package com.careerflow.domain.entities;

import org.hibernate.annotations.DynamicUpdate;
import com.careerflow.domain.entities.base.BaseEntity;
import com.careerflow.domain.valueobjects.Role;
import jakarta.persistence.*;
import lombok.*;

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

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        this.tokenVersion++;
    }

    public boolean isTokenRevoked(Integer tokenVersionClaim) {
        return tokenVersionClaim == null || tokenVersionClaim != tokenVersion;
    }
}
