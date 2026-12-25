
package com.qualitrack.analysis.engine;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import com.qualitrack.repository.AnalysisRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.List;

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


@Transactional
public Optional<Long> claimNextGitHubAnalysis() {

    Optional<Analysis> pending =
            analysisRepository.findNextPendingGitHubForUpdate();

    if (pending.isEmpty()) {
        return Optional.empty();
    }

    Analysis analysis = pending.get();

    analysis.setStatus(AnalysisStatus.RUNNING);

    analysisRepository.save(analysis);

    return Optional.of(analysis.getId());
}


@Transactional(readOnly = true)
public Analysis getClaimedAnalysis(Long analysisId) {

    return analysisRepository.findByIdWithUser(analysisId)
            .orElseThrow(() ->
                    new NoSuchElementException(
                            "Analysis not found: " + analysisId
                    ));
}

@Transactional(readOnly = true)
public List<Analysis> getGitHubAnalysesAwaitingCompletion() {

    return analysisRepository.findRunningGitHubAnalysesWithTaskId();
}

}
