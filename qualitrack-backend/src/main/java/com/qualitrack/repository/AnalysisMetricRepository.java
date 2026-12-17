package com.qualitrack.repository;

import com.qualitrack.entity.AnalysisMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnalysisMetricRepository
        extends JpaRepository<AnalysisMetric, Long> {

    List<AnalysisMetric> findByAnalysisIdOrderByCreatedAtDesc(Long analysisId);

    void deleteByAnalysisId(Long analysisId);
}