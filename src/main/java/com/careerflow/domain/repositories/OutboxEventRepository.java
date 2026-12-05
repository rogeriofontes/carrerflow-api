package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.OutboxEvent;
import com.careerflow.domain.entities.OutboxStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query("SELECT e.id FROM OutboxEvent e WHERE e.status = com.careerflow.domain.entities.OutboxStatus.PENDING"
            + " AND e.availableAt <= :now AND (e.lockedUntil IS NULL OR e.lockedUntil < :now) ORDER BY e.availableAt")
    List<UUID> findDue(@Param("now") LocalDateTime now, Pageable pageable);

    /** Atomically leases a due event; returns 0 when another worker or instance already holds it. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE OutboxEvent e SET e.lockedUntil = :leaseUntil, e.attempts = e.attempts + 1"
            + " WHERE e.id = :id AND e.status = com.careerflow.domain.entities.OutboxStatus.PENDING"
            + " AND e.availableAt <= :now AND (e.lockedUntil IS NULL OR e.lockedUntil < :now)")
    int claim(@Param("id") UUID id, @Param("now") LocalDateTime now, @Param("leaseUntil") LocalDateTime leaseUntil);

    long countByStatus(OutboxStatus status);

    boolean existsByEventTypeAndAggregateIdAndStatusAndCreatedAtAfter(String eventType, UUID aggregateId,
                                                                      OutboxStatus status, LocalDateTime createdAt);

    /** Closes older unclaimed events of the same aggregate; claimed ones are left to their worker. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE OutboxEvent e SET e.status = com.careerflow.domain.entities.OutboxStatus.DONE, e.processedAt = :now,"
            + " e.lastError = 'superseded' WHERE e.eventType = :eventType AND e.aggregateId = :aggregateId"
            + " AND e.status = com.careerflow.domain.entities.OutboxStatus.PENDING"
            + " AND (e.lockedUntil IS NULL OR e.lockedUntil < :now)")
    int supersede(@Param("eventType") String eventType, @Param("aggregateId") UUID aggregateId,
                  @Param("now") LocalDateTime now);
}
