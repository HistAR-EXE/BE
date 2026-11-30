package com.histar.be.quest.narrative;

import com.histar.be.quest.narrative.entity.NarrativeInvestigation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface NarrativeInvestigationRepository extends JpaRepository<NarrativeInvestigation, UUID> {
    Optional<NarrativeInvestigation> findByQuestId(UUID questId);
    Optional<NarrativeInvestigation> findByQuestIdAndEnabledTrue(UUID questId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<NarrativeInvestigation> findForUpdateByQuestId(UUID questId);
    long countByEnabledTrue();
    long countByReviewStatus(String reviewStatus);
    long countByRolloutState(com.histar.be.quest.narrative.entity.NarrativeRolloutState rolloutState);

    // Permanent purge of one pilot (Trash). Children first; published_version_id points back at a version.
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query(value = "UPDATE narrative_investigations SET published_version_id = NULL WHERE id = :id", nativeQuery = true)
    int clearPublishedVersionForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "DELETE FROM narrative_investigation_reviews WHERE investigation_id = :id", nativeQuery = true)
    int deleteReviewsForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "DELETE FROM narrative_rollout_idempotency WHERE investigation_id = :id", nativeQuery = true)
    int deleteRolloutIdempotencyForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "DELETE FROM user_narrative_investigation_progress WHERE investigation_id = :id", nativeQuery = true)
    int deleteProgressForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "DELETE FROM narrative_investigation_versions WHERE investigation_id = :id", nativeQuery = true)
    int deleteVersionsForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "DELETE FROM narrative_investigations WHERE id = :id", nativeQuery = true)
    int deleteRowForPurge(@org.springframework.data.repository.query.Param("id") UUID id);

    /** Removes the pilot and everything that hangs off it, in foreign-key order. */
    default void purgeWithChildren(UUID investigationId) {
        clearPublishedVersionForPurge(investigationId);
        deleteReviewsForPurge(investigationId);
        deleteRolloutIdempotencyForPurge(investigationId);
        deleteProgressForPurge(investigationId);
        deleteVersionsForPurge(investigationId);
        deleteRowForPurge(investigationId);
    }
}
