
package com.qualitrack.controller;

import com.qualitrack.analysis.engine.AnalysisService;
import com.qualitrack.dto.response.AnalysisResponse;
import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import com.qualitrack.entity.SourceType;
import com.qualitrack.entity.User;
import com.qualitrack.repository.AnalysisRepository;
import com.qualitrack.repository.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.qualitrack.dto.response.AnalysisStatisticsResponse;

import java.util.List;

import com.qualitrack.dto.request.GitHubAnalysisCallbackRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {


    private final AnalysisService analysisService;
    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;
     @Value("${app.github.callback-secret:}")
private String callbackSecret;

    public AnalysisController(
            AnalysisService analysisService,
            AnalysisRepository analysisRepository,
            UserRepository userRepository) {

        this.analysisService = analysisService;
        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
    }

    // REQUEST DTO
    public record AnalysisRequest(
        @NotBlank
        @Size(max = 150)
        String projectName,

        @NotNull
        SourceType sourceType,

        @Size(max = 2048)
        String repositoryUrl,

        @NotNull
        Boolean publicAnalysisConsent
) {}

    // STATUS UPDATE DTO
    public record StatusUpdateRequest(
            @NotNull AnalysisStatus status
    ) {}

    // CREATE ANALYSIS
    @PostMapping
    public ResponseEntity<AnalysisResponse> createAnalysis(
            @Valid @RequestBody AnalysisRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        if (!Boolean.TRUE.equals(request.publicAnalysisConsent())) {
    throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "You must consent to public SonarCloud analysis before submitting."
    );
}

        if (request.sourceType() == SourceType.GITHUB) {
            if (request.repositoryUrl() == null ||
                    request.repositoryUrl().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "GitHub repository URL is required"
                );
            }
        }

        if (request.sourceType() == SourceType.ZIP &&
                request.repositoryUrl() != null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "ZIP submissions should not contain a repository URL"
            );
        }

        Analysis analysis = analysisService.createAnalysis(
        user.getId(),
        request.projectName().trim(),
        request.sourceType(),
        request.repositoryUrl(),
        request.publicAnalysisConsent()
);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(AnalysisResponse.from(analysis));
    }

    // GET CURRENT USER'S ANALYSES
    @GetMapping
    public ResponseEntity<List<AnalysisResponse>> getMyAnalyses(
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        List<AnalysisResponse> analyses = analysisRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(AnalysisResponse::from)
                .toList();

        return ResponseEntity.ok(analyses);
    }

// GET CURRENT USER'S ANALYSIS STATISTICS
@GetMapping("/statistics")
public ResponseEntity<AnalysisStatisticsResponse> getStatistics(
        Authentication authentication) {

    User user = getAuthenticatedUser(authentication);

    AnalysisStatisticsResponse statistics =
            analysisService.getStatistics(user.getId());

    return ResponseEntity.ok(statistics);
}


    // GET SINGLE ANALYSIS
    @GetMapping("/{id}")
    public ResponseEntity<AnalysisResponse> getAnalysis(
            @PathVariable Long id,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        Analysis analysis = analysisRepository
                .findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"
                ));

        return ResponseEntity.ok(
                AnalysisResponse.from(analysis)
        );
    }

    // DELETE ANALYSIS
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAnalysis(
            @PathVariable Long id,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        Analysis analysis = analysisRepository
                .findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"
                ));

        analysisRepository.delete(analysis);

        return ResponseEntity.noContent().build();
    }

    // UPDATE ANALYSIS STATUS
    @PatchMapping("/{id}/status")
    public ResponseEntity<AnalysisResponse> updateAnalysisStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        Analysis analysis = analysisService.updateStatus(
                id,
                user.getId(),
                request.status()
        );

        return ResponseEntity.ok(
                AnalysisResponse.from(analysis)
        );
    }

    // AUTHENTICATED USER
    private User getAuthenticatedUser(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));
    }

    // GITHUB ACTIONS CALLBACK
    @PostMapping("/internal/github-callback")
    public ResponseEntity<Void> githubAnalysisCallback(
            @RequestHeader(
                    value = "X-QualiTrack-Secret",
                    required = false
            ) String suppliedSecret,
            @Valid @RequestBody GitHubAnalysisCallbackRequest request) {

        if (callbackSecret == null || callbackSecret.isBlank()
                || suppliedSecret == null
                || !MessageDigest.isEqual(
                        callbackSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        suppliedSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid callback authentication."
            );
        }

        Analysis analysis = analysisRepository
                .findById(request.analysisId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found."
                ));

        boolean statusMatches =
        analysis.getStatus() == AnalysisStatus.RUNNING;

boolean sourceMatches =
        analysis.getSourceType() == SourceType.GITHUB;

boolean consentMatches =
        analysis.isPublicAnalysisConsent();

boolean projectKeyMatches =
        request.projectKey() != null
        && request.projectKey().equals(analysis.getSonarProjectKey());

if (!statusMatches || !sourceMatches
        || !consentMatches || !projectKeyMatches) {

    org.slf4j.LoggerFactory
            .getLogger(AnalysisController.class)
            .error(
                    "GitHub callback mismatch | Analysis ID: {} | "
                    + "Status: {} | Source: {} | Consent: {} | "
                    + "Project key matches: {}",
                    request.analysisId(),
                    analysis.getStatus(),
                    analysis.getSourceType(),
                    consentMatches,
                    projectKeyMatches
            );

    throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Callback does not match the active analysis."
    );
}

        if (Boolean.TRUE.equals(request.success())) {

            if (request.taskId() == null || request.taskId().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "SonarCloud task ID is required for successful scans."
                );
            }

            analysisService.saveSonarTaskId(
                    request.analysisId(),
                    request.taskId(),
                    request.projectKey()
            );

            if (request.language() != null
                    && !request.language().isBlank()) {

                analysisService.saveAnalysisResults(
                        request.analysisId(),
                        request.language(),
                        request.projectKey()
                );
            }

        } else {

            analysisService.failAnalysis(
                    request.analysisId(),
                    request.failureReason()
            );
        }

        return ResponseEntity.accepted().build();
    }
}
