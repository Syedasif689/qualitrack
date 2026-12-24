
package com.qualitrack.analysis.engine;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import com.qualitrack.repository.AnalysisRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AnalysisJobService {

    private final AnalysisRepository analysisRepository;

    public AnalysisJobService(
            AnalysisRepository analysisRepository) {
        this.analysisRepository = analysisRepository;
    }

    @Transactional
    public Optional<Long> claimNextAnalysis() {

        Optional<Analysis> pending =
                analysisRepository.findNextPendingForUpdate();

        if (pending.isEmpty()) {
            return Optional.empty();
        }

        Analysis analysis = pending.get();

        analysis.setStatus(AnalysisStatus.RUNNING);

        analysisRepository.save(analysis);

        return Optional.of(analysis.getId());
    }
}
