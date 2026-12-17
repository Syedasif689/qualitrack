
package com.qualitrack.controller;

import com.qualitrack.analysis.metrics.AnalysisMetricService;
import com.qualitrack.dto.response.AnalysisMetricResponse;
import com.qualitrack.entity.MetricType;
import com.qualitrack.entity.User;
import com.qualitrack.repository.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/analysis/{analysisId}/metrics")
public class AnalysisMetricController {

    private final AnalysisMetricService metricService;
    private final UserRepository userRepository;

    public AnalysisMetricController(
            AnalysisMetricService metricService,
            UserRepository userRepository) {
        this.metricService = metricService;
        this.userRepository = userRepository;
    }

    public record MetricRequest(
            @NotBlank @Size(max = 100) String metricKey,
            @NotBlank @Size(max = 255) String metricValue,
            @NotNull MetricType metricType
    ) {}

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnalysisMetricResponse addMetric(
            @PathVariable Long analysisId,
            @Valid @RequestBody MetricRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return metricService.addMetric(
                analysisId,
                user.getId(),
                request.metricKey(),
                request.metricValue(),
                request.metricType()
        );
    }

    @GetMapping
    public List<AnalysisMetricResponse> getMetrics(
            @PathVariable Long analysisId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return metricService.getMetrics(analysisId, user.getId());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMetrics(
            @PathVariable Long analysisId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        metricService.deleteMetrics(analysisId, user.getId());
    }
}
