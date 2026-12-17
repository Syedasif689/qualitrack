
package com.qualitrack.repository;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {

    List<Analysis> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Analysis> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, AnalysisStatus status);
}
