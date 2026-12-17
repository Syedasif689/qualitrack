package com.qualitrack.controller;

import com.qualitrack.analysis.recommendations.RecommendationService;
import com.qualitrack.dto.response.RecommendationResponse;
import com.qualitrack.entity.RecommendationStatus;
import com.qualitrack.entity.User;
import com.qualitrack.repository.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analysis/{analysisId}/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final UserRepository userRepository;

    public RecommendationController(
            RecommendationService recommendationService,
            UserRepository userRepository) {

        this.recommendationService = recommendationService;
        this.userRepository = userRepository;
    }

    public record StatusUpdateRequest(
            @NotNull RecommendationStatus status
    ) {}

    private User getAuthenticatedUser(Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new org.springframework.web.server.ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"));
    }

    // Generate recommendations using stored metrics.
    @PostMapping("/generate")
    public List<RecommendationResponse> generateRecommendations(
            @PathVariable Long analysisId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return recommendationService.generateRecommendations(
                analysisId, user.getId());
    }

    // Retrieve recommendations.
    @GetMapping
    public List<RecommendationResponse> getRecommendations(
            @PathVariable Long analysisId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return recommendationService.getRecommendations(
                analysisId, user.getId());
    }

    // Update recommendation status.
    @PatchMapping("/{recommendationId}/status")
    public RecommendationResponse updateStatus(
            @PathVariable Long analysisId,
            @PathVariable Long recommendationId,
            @Valid @RequestBody StatusUpdateRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return recommendationService.updateStatus(
                recommendationId,
                analysisId,
                user.getId(),
                request.status());
    }

    // Delete all recommendations for an analysis.
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRecommendations(
            @PathVariable Long analysisId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        recommendationService.deleteRecommendations(
                analysisId, user.getId());
    }
}