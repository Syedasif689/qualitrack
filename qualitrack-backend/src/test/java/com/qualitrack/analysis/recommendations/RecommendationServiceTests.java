
package com.qualitrack.analysis.recommendations;

import com.qualitrack.dto.response.RecommendationResponse;
import com.qualitrack.entity.*;
import com.qualitrack.repository.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTests {

    @Mock
    private RecommendationRepository recommendationRepository;

    @Mock
    private AnalysisRepository analysisRepository;

    @Mock
    private AnalysisMetricRepository metricRepository;

    @Mock
    private RecommendationEngine recommendationEngine;

    @InjectMocks
    private RecommendationService recommendationService;

    private Analysis analysis;

    private final Long analysisId = 1L;
    private final Long userId = 10L;

    @BeforeEach
    void setUp() {
        analysis = mock(Analysis.class);
        lenient().when(analysis.getId()).thenReturn(analysisId);
    }

    private Recommendation createRecommendation(
            String title,
            String description,
            String action,
            RecommendationSeverity severity,
            RecommendationStatus status) {

        Recommendation recommendation = new Recommendation();

        recommendation.setTitle(title);
        recommendation.setDescription(description);
        recommendation.setSuggestedAction(action);
        recommendation.setSeverity(severity);
        recommendation.setStatus(status);
        recommendation.setAnalysis(analysis);

        return recommendation;
    }

    private void mockValidAnalysis() {
        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.of(analysis));
    }

    // --------------------------------------------------
    // GENERATE RECOMMENDATIONS
    // --------------------------------------------------

    @Test
    void generateRecommendationsShouldCreateNewRecommendations() {

        mockValidAnalysis();

        Recommendation generated = createRecommendation(
                "Fix Bugs",
                "Multiple bugs detected",
                "Fix the reported bugs",
                RecommendationSeverity.HIGH,
                RecommendationStatus.OPEN
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>());

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of(generated));

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertEquals(1, result.size());
        assertEquals("Fix Bugs", result.get(0).title());
        assertEquals(analysisId, result.get(0).analysisId());

        verify(recommendationRepository).saveAll(anyList());
        verify(recommendationRepository, never()).delete(any());
    }

    @Test
    void generateRecommendationsShouldReturnEmptyListWhenNoRulesMatch() {

        mockValidAnalysis();

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>());

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of());

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertTrue(result.isEmpty());
        verify(recommendationRepository).saveAll(anyList());
    }

    @Test
    void generateRecommendationsShouldUpdateExistingAndPreserveStatus() {

        mockValidAnalysis();

        RecommendationStatus originalStatus =
                RecommendationStatus.values()[0];

        Recommendation existing = createRecommendation(
                "Fix Bugs",
                "Old description",
                "Old action",
                RecommendationSeverity.MEDIUM,
                originalStatus
        );

        Recommendation generated = createRecommendation(
                "Fix Bugs",
                "Updated description",
                "Updated action",
                RecommendationSeverity.CRITICAL,
                RecommendationStatus.values()[
                        RecommendationStatus.values().length - 1]
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>(List.of(existing)));

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of(generated));

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertEquals(1, result.size());
        assertEquals("Updated description", existing.getDescription());
        assertEquals("Updated action", existing.getSuggestedAction());
        assertEquals(RecommendationSeverity.CRITICAL,
                existing.getSeverity());

        assertEquals(originalStatus, existing.getStatus());

        verify(recommendationRepository, never()).delete(existing);
    }

    @Test
    void generateRecommendationsShouldIgnoreDuplicateGeneratedTitles() {

        mockValidAnalysis();

        Recommendation first = createRecommendation(
                "Fix Bugs", "First", "Action 1",
                RecommendationSeverity.HIGH,
                RecommendationStatus.OPEN
        );

        Recommendation duplicate = createRecommendation(
                " fix bugs ", "Second", "Action 2",
                RecommendationSeverity.MEDIUM,
                RecommendationStatus.OPEN
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>());

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of(first, duplicate));

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertEquals(1, result.size());
        assertEquals("Fix Bugs", result.get(0).title());
    }

    @Test
    void generateRecommendationsShouldDeleteOutdatedRecommendations() {

        mockValidAnalysis();

        Recommendation outdated = createRecommendation(
                "Old Recommendation",
                "Old description",
                "Old action",
                RecommendationSeverity.LOW,
                RecommendationStatus.OPEN
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>(List.of(outdated)));

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of());

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertTrue(result.isEmpty());
        verify(recommendationRepository).delete(outdated);
    }

    @Test
    void generateRecommendationsShouldMatchTitlesIgnoringCaseAndSpaces() {

        mockValidAnalysis();

        Recommendation existing = createRecommendation(
                "  FIX BUGS  ",
                "Old description",
                "Old action",
                RecommendationSeverity.LOW,
                RecommendationStatus.OPEN
        );

        Recommendation generated = createRecommendation(
                "fix bugs",
                "New description",
                "New action",
                RecommendationSeverity.HIGH,
                RecommendationStatus.OPEN
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(new ArrayList<>(List.of(existing)));

        when(metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        when(recommendationEngine.generateRecommendations(
                analysis, List.of()))
                .thenReturn(List.of(generated));

        when(recommendationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<RecommendationResponse> result =
                recommendationService.generateRecommendations(
                        analysisId, userId);

        assertEquals(1, result.size());
        assertEquals("New description", existing.getDescription());
        assertEquals(RecommendationSeverity.HIGH, existing.getSeverity());
    }

    @Test
    void generateRecommendationsShouldRejectUnauthorizedAnalysis() {

        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.generateRecommendations(
                        analysisId, userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(recommendationEngine);
        verify(recommendationRepository, never()).saveAll(anyList());
    }

    // --------------------------------------------------
    // GET RECOMMENDATIONS
    // --------------------------------------------------

    @Test
    void getRecommendationsShouldReturnExistingRecommendations() {

        mockValidAnalysis();

        Recommendation recommendation = createRecommendation(
                "Improve Coverage",
                "Coverage is low",
                "Add unit tests",
                RecommendationSeverity.MEDIUM,
                RecommendationStatus.OPEN
        );

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of(recommendation));

        List<RecommendationResponse> result =
                recommendationService.getRecommendations(
                        analysisId, userId);

        assertEquals(1, result.size());
        assertEquals("Improve Coverage", result.get(0).title());
        assertEquals(analysisId, result.get(0).analysisId());
    }

    @Test
    void getRecommendationsShouldReturnEmptyListWhenNoneExist() {

        mockValidAnalysis();

        when(recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
                .thenReturn(List.of());

        List<RecommendationResponse> result =
                recommendationService.getRecommendations(
                        analysisId, userId);

        assertTrue(result.isEmpty());
    }

    @Test
    void getRecommendationsShouldRejectUnauthorizedAnalysis() {

        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.getRecommendations(
                        analysisId, userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(recommendationRepository, never())
                .findByAnalysisIdOrderByCreatedAtDesc(anyLong());
    }

    // --------------------------------------------------
    // UPDATE STATUS
    // --------------------------------------------------

    @Test
    void updateStatusShouldUpdateRecommendationStatus() {

        mockValidAnalysis();

        Recommendation recommendation = createRecommendation(
                "Fix Security",
                "Security issue",
                "Review security",
                RecommendationSeverity.CRITICAL,
                RecommendationStatus.OPEN
        );

        Long recommendationId = 5L;

        when(recommendationRepository.findById(recommendationId))
                .thenReturn(Optional.of(recommendation));

        when(recommendationRepository.save(recommendation))
                .thenReturn(recommendation);

        RecommendationStatus newStatus =
                RecommendationStatus.values()[
                        RecommendationStatus.values().length - 1];

        RecommendationResponse result =
                recommendationService.updateStatus(
                        recommendationId,
                        analysisId,
                        userId,
                        newStatus
                );

        assertEquals(newStatus, recommendation.getStatus());
        assertEquals(newStatus, result.status());
        assertEquals("Fix Security", result.title());
    }

    @Test
    void updateStatusShouldReturnNotFoundWhenRecommendationDoesNotExist() {

        mockValidAnalysis();

        when(recommendationRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.updateStatus(
                        99L,
                        analysisId,
                        userId,
                        RecommendationStatus.values()[0])
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(recommendationRepository, never()).save(any());
    }

    @Test
    void updateStatusShouldRejectRecommendationFromAnotherAnalysis() {

        mockValidAnalysis();

        Analysis anotherAnalysis = mock(Analysis.class);
        when(anotherAnalysis.getId()).thenReturn(999L);

        Recommendation recommendation = createRecommendation(
                "Fix Bugs",
                "Description",
                "Action",
                RecommendationSeverity.HIGH,
                RecommendationStatus.OPEN
        );

        recommendation.setAnalysis(anotherAnalysis);

        when(recommendationRepository.findById(5L))
                .thenReturn(Optional.of(recommendation));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.updateStatus(
                        5L,
                        analysisId,
                        userId,
                        RecommendationStatus.values()[0])
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(recommendationRepository, never()).save(any());
    }

    @Test
    void updateStatusShouldRejectUnauthorizedAnalysis() {

        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.updateStatus(
                        5L,
                        analysisId,
                        userId,
                        RecommendationStatus.values()[0])
        );

        verify(recommendationRepository, never()).findById(anyLong());
    }

    // --------------------------------------------------
    // DELETE RECOMMENDATIONS
    // --------------------------------------------------

    @Test
    void deleteRecommendationsShouldDeleteByAnalysisId() {

        mockValidAnalysis();

        recommendationService.deleteRecommendations(analysisId, userId);

        verify(recommendationRepository)
                .deleteByAnalysisId(analysisId);
    }

    @Test
    void deleteRecommendationsShouldRejectUnauthorizedAnalysis() {

        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> recommendationService.deleteRecommendations(
                        analysisId, userId)
        );

        verify(recommendationRepository, never())
                .deleteByAnalysisId(anyLong());
    }

@Test
void generateRecommendationsShouldHandleNullTitles() {

    mockValidAnalysis();

    Recommendation existing = createRecommendation(
            null,
            "Old description",
            "Old action",
            RecommendationSeverity.MEDIUM,
            RecommendationStatus.OPEN
    );

    Recommendation generated = createRecommendation(
            null,
            "Updated description",
            "Updated action",
            RecommendationSeverity.HIGH,
            RecommendationStatus.OPEN
    );

    when(recommendationRepository
            .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
            .thenReturn(new ArrayList<>(List.of(existing)));

    when(metricRepository
            .findByAnalysisIdOrderByCreatedAtDesc(analysisId))
            .thenReturn(List.of());

    when(recommendationEngine.generateRecommendations(
            analysis, List.of()))
            .thenReturn(List.of(generated));

    when(recommendationRepository.saveAll(anyList()))
            .thenAnswer(invocation -> invocation.getArgument(0));

    List<RecommendationResponse> result =
            recommendationService.generateRecommendations(
                    analysisId, userId);

    assertEquals(1, result.size());
    assertNull(result.get(0).title());
    assertEquals("Updated description", existing.getDescription());

    verify(recommendationRepository, never()).delete(existing);
}


}
