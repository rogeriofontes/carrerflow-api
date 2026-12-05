package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByUserId(UUID userId, Pageable pageable);

    Page<Notification> findByUserIdAndReadAtIsNull(UUID userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(UUID userId);

    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query("UPDATE Notification n SET n.readAt = :now WHERE n.user.id = :userId AND n.readAt IS NULL")
    int markAllRead(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.user.id = :userId")
    int deleteByUserId(@Param("userId") UUID userId);

    /** Removes an applicant's name from the notifications sent to the companies they applied to. */
    @Modifying
    @Query("UPDATE Notification n SET n.message = replace(replace(n.message, :received, :receivedAnon), :changed, :changedAnon)"
            + " WHERE n.user.id IN (SELECT a.company.user.id FROM JobApplication a WHERE a.user.id = :userId)")
    int redactApplicantName(@Param("userId") UUID userId, @Param("received") String received,
                            @Param("receivedAnon") String receivedAnon, @Param("changed") String changed,
                            @Param("changedAnon") String changedAnon);
}
