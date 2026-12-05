package com.careerflow.domain.entities;

import com.careerflow.domain.entities.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "companies")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Company extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String segment;

    private String description;

    private String website;

    /** Digits only (14). */
    @Column(length = 14, unique = true)
    private String cnpj;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    private LocalDateTime deletedAt;

    /** Additional COMPANY users that act on behalf of the company; the owner ({@link #user}) manages them. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "company_recruiters",
            joinColumns = @JoinColumn(name = "company_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @Builder.Default
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<User> recruiters = new ArrayList<>();

    public boolean isOwner(UUID userId) {
        return user != null && user.getId().equals(userId);
    }

    public boolean hasMember(UUID userId) {
        return userId != null && (isOwner(userId) || recruiters.stream().anyMatch(r -> r.getId().equals(userId)));
    }

    /** Owner first, then recruiters. */
    public List<User> members() {
        List<User> members = new ArrayList<>();
        members.add(user);
        members.addAll(recruiters);
        return members;
    }
}
