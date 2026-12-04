package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InstitutionRepository extends JpaRepository<Institution, UUID> {

    Optional<Institution> findByUserId(UUID userId);

    Optional<Institution> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);
}
