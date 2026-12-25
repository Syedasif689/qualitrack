
package com.qualitrack.repository;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;


public interface AnalysisRepository
        extends JpaRepository<Analysis, Long> {

    List<Analysis> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Analysis> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, AnalysisStatus status);

    // Claim only pending ZIP analyses.
    @Query(value = """
            SELECT *
            FROM analyses
            WHERE status = 'PENDING'
              AND source_type = 'ZIP'
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Analysis> findNextPendingForUpdate();

    // Claim only pending GitHub analyses.
    @Query(value = """
            SELECT *
            FROM analyses
            WHERE status = 'PENDING'
              AND source_type = 'GITHUB'
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Analysis> findNextPendingGitHubForUpdate();

    // Fetch analysis together with its user.
    @Query("""
            SELECT a
            FROM Analysis a
            JOIN FETCH a.user
            WHERE a.id = :analysisId
            """)
    Optional<Analysis> findByIdWithUser(
            @Param("analysisId") Long analysisId
    );

    // Find GitHub analyses waiting for SonarCloud completion.
@Query("""
        SELECT a
        FROM Analysis a
        WHERE a.status = com.qualitrack.entity.AnalysisStatus.RUNNING
          AND a.sourceType = com.qualitrack.entity.SourceType.GITHUB
          AND a.sonarCeTaskId IS NOT NULL
        ORDER BY a.createdAt ASC
        """)
List<Analysis> findRunningGitHubAnalysesWithTaskId();

}
