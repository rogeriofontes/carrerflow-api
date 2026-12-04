package com.careerflow.domain.repositories;

import java.util.Collection;
import com.careerflow.domain.entities.Resume;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    List<Resume> findByUserId(UUID userId);

    List<Resume> findByUserIdIn(Collection<UUID> userIds);
}
