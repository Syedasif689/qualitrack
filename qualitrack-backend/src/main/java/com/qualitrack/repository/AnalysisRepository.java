
package com.qualitrack.repository;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.query.Param;
public interface AnalysisRepository
        extends JpaRepository<Analysis, Long> {

    List<Analysis> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Analysis> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, AnalysisStatus status);

    // Atomically select an available pending analysis.
    // Must be called inside a transaction.
    @Query(value = """
            SELECT *
            FROM analyses
            WHERE status = 'PENDING'
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)

    Optional<Analysis> findNextPendingForUpdate();
    @Query("""
        SELECT a
        FROM Analysis a
        JOIN FETCH a.user
        WHERE a.id = :analysisId
        """)
Optional<Analysis> findByIdWithUser(
        @Param("analysisId") Long analysisId
);
}
