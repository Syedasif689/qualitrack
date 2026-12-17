
package com.qualitrack.repository;

import com.qualitrack.entity.AnalysisMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnalysisMetricRepository
        extends JpaRepository<AnalysisMetric, Long> {

    List<AnalysisMetric> findByAnalysisIdOrderByCreatedAtDesc(
            Long analysisId);

    Optional<AnalysisMetric> findByAnalysisIdAndMetricKey(
            Long analysisId, String metricKey);

    void deleteByAnalysisId(Long analysisId);
}
