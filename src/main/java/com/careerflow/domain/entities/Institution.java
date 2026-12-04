package com.careerflow.domain.entities;

import com.careerflow.domain.entities.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "institutions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Institution extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String website;

    /** Shared with students so they can link their profile to this institution. */
    @Column(name = "invite_code", nullable = false, unique = true, length = 20)
    private String inviteCode;

    /** Concurrent edits (e.g. profile update vs. invite rotation) fail instead of restoring a revoked code. */
    @Version
    private Long version;
}
