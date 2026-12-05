package com.careerflow.domain.repositories;

import com.careerflow.domain.entities.User;
import com.careerflow.domain.valueobjects.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    long countByRoleAndActiveTrue(Role role);

    /** Atomic so concurrent changes never reuse a token version or overwrite other columns. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE User u SET u.password = :password, u.tokenVersion = u.tokenVersion + 1,"
            + " u.lastModifiedDate = CURRENT_TIMESTAMP, u.lastModifiedBy = u.email WHERE u.id = :id")
    int updatePasswordAndRevokeTokens(@Param("id") UUID id, @Param("password") String encodedPassword);

    /** No-op update that takes the user's row lock, serializing per-user operations (e.g. password resets). */
    @Modifying
    @Query("UPDATE User u SET u.tokenVersion = u.tokenVersion WHERE u.id = :id")
    int lockById(@Param("id") UUID id);
}
