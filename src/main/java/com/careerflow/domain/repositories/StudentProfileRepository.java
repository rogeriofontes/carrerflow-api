package com.careerflow.domain.repositories;

import java.util.Collection;
import org.springframework.data.jpa.repository.Modifying;
import com.careerflow.domain.entities.Institution;
import com.careerflow.domain.entities.StudentProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StudentProfileRepository extends JpaRepository<StudentProfile, UUID> {

    Optional<StudentProfile> findByUserId(UUID userId);

    List<StudentProfile> findByUserIdIn(Collection<UUID> userIds);

    @Query("SELECT DISTINCT sp FROM StudentProfile sp JOIN sp.skills s WHERE LOWER(TRIM(s)) IN :skills"
            + " AND sp.overallScore >= :minScore AND sp.challengesCompleted >= :minChallenges")
    List<StudentProfile> findCandidatesForSkills(@Param("skills") Collection<String> lowerCaseSkills,
                                                 @Param("minScore") Double minScore,
                                                 @Param("minChallenges") int minChallenges);

    Page<StudentProfile> findByLinkedInstitutionId(UUID institutionId, Pageable pageable);

    long countByLinkedInstitutionId(UUID institutionId);

    @Modifying
    @Query("UPDATE StudentProfile sp SET sp.linkedInstitution = NULL WHERE sp.linkedInstitution.id = :institutionId")
    int unlinkInstitution(@Param("institutionId") UUID institutionId);

    // Targeted updates: enrollment and background scoring never overwrite each other's columns.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE StudentProfile sp SET sp.linkedInstitution = :institution, sp.lastModifiedDate = CURRENT_TIMESTAMP, sp.lastModifiedBy = :modifiedBy WHERE sp.id = :id")
    int setLinkedInstitution(@Param("id") UUID id, @Param("institution") Institution institution,
                             @Param("modifiedBy") String modifiedBy);

    /** Only unlinks if the student is still linked to that institution (it may have transferred meanwhile). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE StudentProfile sp SET sp.linkedInstitution = NULL, sp.lastModifiedDate = CURRENT_TIMESTAMP, sp.lastModifiedBy = :modifiedBy"
            + " WHERE sp.id = :id AND sp.linkedInstitution.id = :institutionId")
    int unlinkFromInstitution(@Param("id") UUID id, @Param("institutionId") UUID institutionId,
                              @Param("modifiedBy") String modifiedBy);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE StudentProfile sp SET sp.overallScore = :score, sp.challengesCompleted = :challengesCompleted"
            + ", sp.lastModifiedDate = CURRENT_TIMESTAMP, sp.lastModifiedBy = :modifiedBy WHERE sp.id = :id")
    int updateScore(@Param("id") UUID id, @Param("score") Double score,
                    @Param("challengesCompleted") int challengesCompleted,
                    @Param("modifiedBy") String modifiedBy);

    @Query("SELECT sp FROM StudentProfile sp WHERE sp.overallScore >= :minScore"
            + " AND sp.challengesCompleted >= :minChallenges ORDER BY sp.overallScore DESC")
    Page<StudentProfile> findByMinScore(@Param("minScore") Double minScore,
                                        @Param("minChallenges") int minChallenges,
                                        Pageable pageable);

    @Query("SELECT sp FROM StudentProfile sp JOIN sp.skills s WHERE s IN :skills")
    Page<StudentProfile> findBySkillsIn(@Param("skills") List<String> skills, Pageable pageable);

    @Query("SELECT sp FROM StudentProfile sp JOIN sp.skills s WHERE s IN :skills AND sp.overallScore >= :minScore"
            + " AND sp.challengesCompleted >= :minChallenges ORDER BY sp.overallScore DESC")
    Page<StudentProfile> findBySkillsAndMinScore(@Param("skills") List<String> skills,
                                                  @Param("minScore") Double minScore,
                                                  @Param("minChallenges") int minChallenges,
                                                  Pageable pageable);
}
