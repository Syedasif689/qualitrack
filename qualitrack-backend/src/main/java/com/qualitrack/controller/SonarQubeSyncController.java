
package com.qualitrack.controller;

import com.qualitrack.analysis.metrics.AnalysisMetricService;
import com.qualitrack.dto.response.AnalysisMetricResponse;
import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.User;
import com.qualitrack.repository.AnalysisRepository;
import com.qualitrack.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/analysis")
public class SonarQubeSyncController {

    private final AnalysisMetricService metricService;
    private final UserRepository userRepository;
    private final AnalysisRepository analysisRepository;

    public SonarQubeSyncController(
            AnalysisMetricService metricService,
            UserRepository userRepository,
            AnalysisRepository analysisRepository) {

        this.metricService = metricService;
        this.userRepository = userRepository;
        this.analysisRepository = analysisRepository;
    }

    @PostMapping("/{analysisId}/sync-sonarqube")
    public List<AnalysisMetricResponse> syncSonarQubeMetrics(
            @PathVariable Long analysisId,
            Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"));

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"));

        String projectKey = analysis.getSonarProjectKey();

        if (projectKey == null || projectKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SonarQube project is not linked to this analysis");
        }

        return metricService.syncSonarQubeMetrics(
                analysisId,
                user.getId(),
                projectKey
        );
    }
}
