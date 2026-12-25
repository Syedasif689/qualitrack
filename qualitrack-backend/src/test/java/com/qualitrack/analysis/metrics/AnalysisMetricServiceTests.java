
package com.qualitrack.analysis.metrics;

import com.qualitrack.analysis.tools.SonarQubeService;
import com.qualitrack.dto.response.AnalysisMetricResponse;
import com.qualitrack.dto.response.SonarQubeMetricsResponse;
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
class AnalysisMetricServiceTests {

    @Mock
    private AnalysisMetricRepository metricRepository;

    @Mock
    private AnalysisRepository analysisRepository;

    @Mock
    private SonarQubeService sonarQubeService;

    @InjectMocks
    private AnalysisMetricService analysisMetricService;

    private Analysis analysis;

    private final Long analysisId = 1L;
    private final Long userId = 10L;

    @BeforeEach
    void setUp() {
        analysis = mock(Analysis.class);
        lenient().when(analysis.getId()).thenReturn(analysisId);
    }

    private void mockValidAnalysis() {
        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.of(analysis));
    }

    private AnalysisMetric createMetric(
            String key,
            String value,
            MetricType type) {

        AnalysisMetric metric = new AnalysisMetric();
        metric.setAnalysis(analysis);
        metric.setMetricKey(key);
        metric.setMetricValue(value);
        metric.setMetricType(type);

        return metric;
    }

    // ADD METRIC TESTS

    @Test
    void addMetricShouldCreateNewMetric() {

        mockValidAnalysis();



        when(metricRepository
                .findByAnalysisIdAndMetricKey(analysisId, "BUGS"))
                .thenReturn(Optional.empty());

        when(metricRepository.save(any(AnalysisMetric.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AnalysisMetricResponse result =
                analysisMetricService.addMetric(
                        analysisId, userId,
                        " bugs ", "5", MetricType.NUMERIC);

        assertEquals("BUGS", result.metricKey());
        assertEquals("5", result.metricValue());
        assertEquals(MetricType.NUMERIC, result.metricType());

        verify(metricRepository).save(any(AnalysisMetric.class));
    }

    @Test
    void addMetricShouldUpdateExistingMetric() {

        mockValidAnalysis();

        AnalysisMetric existing = createMetric(
                "BUGS", "2", MetricType.NUMERIC);

        when(metricRepository
                .findByAnalysisIdAndMetricKey(analysisId, "BUGS"))
                .thenReturn(Optional.of(existing));

        when(metricRepository.save(existing))
                .thenReturn(existing);

        AnalysisMetricResponse result =
                analysisMetricService.addMetric(
                        analysisId, userId,
                        "bugs", "8", MetricType.NUMERIC);

        assertEquals("8", result.metricValue());
        assertEquals("BUGS", result.metricKey());

        verify(metricRepository).save(existing);
    }

    @Test
    void addMetricShouldRejectUnauthorizedAnalysis() {

        when(analysisRepository.findByIdAndUserId(analysisId, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> analysisMetricService.addMetric(
                        analysisId, userId,
                        "BUGS", "5", MetricType.NUMERIC)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(metricRepository);
    }

    @Test
void getMetricsShouldReturnExistingMetrics() {
    mockValidAnalysis();

    AnalysisMetric metric = createMetric(
            "BUGS", "5", MetricType.NUMERIC);

    when(metricRepository.findByAnalysisIdOrderByCreatedAtDesc(analysisId))
            .thenReturn(List.of(metric));

    List<AnalysisMetricResponse> result =
            analysisMetricService.getMetrics(analysisId, userId);

    assertEquals(1, result.size());
    assertEquals("BUGS", result.get(0).metricKey());
    assertEquals("5", result.get(0).metricValue());
}

@Test
void getMetricsShouldReturnEmptyListWhenNoMetricsExist() {
    mockValidAnalysis();

    when(metricRepository.findByAnalysisIdOrderByCreatedAtDesc(analysisId))
            .thenReturn(List.of());

    List<AnalysisMetricResponse> result =
            analysisMetricService.getMetrics(analysisId, userId);

    assertTrue(result.isEmpty());
}
@Test
void getMetricsShouldRejectUnauthorizedAnalysis() {
    when(analysisRepository.findByIdAndUserId(analysisId, userId))
            .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> analysisMetricService.getMetrics(analysisId, userId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

    verify(metricRepository, never())
            .findByAnalysisIdOrderByCreatedAtDesc(anyLong());
}
@Test
void deleteMetricsShouldDeleteAllMetricsForAnalysis() {
    mockValidAnalysis();

    analysisMetricService.deleteMetrics(analysisId, userId);

    verify(metricRepository).deleteByAnalysisId(analysisId);
}

@Test
void deleteMetricsShouldRejectUnauthorizedAnalysis() {
    when(analysisRepository.findByIdAndUserId(analysisId, userId))
            .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> analysisMetricService.deleteMetrics(analysisId, userId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

    verify(metricRepository, never()).deleteByAnalysisId(anyLong());
}
@Test
void syncSonarQubeMetricsShouldSaveSupportedMetrics() {
    mockValidAnalysis();

    SonarQubeMetricsResponse sonarResponse =
            new SonarQubeMetricsResponse(
                    "project-key",
                    "QualiTrack",
                    List.of(
                            new SonarQubeMetricsResponse.Metric(
                                    "bugs", "5", false),
                            new SonarQubeMetricsResponse.Metric(
                                    "coverage", "85.5", false),
                            new SonarQubeMetricsResponse.Metric(
                                    "security_rating", "2", false)
                    )
            );

    when(sonarQubeService.getProjectMeasures("project-key"))
            .thenReturn(sonarResponse);

    when(metricRepository.findByAnalysisIdAndMetricKey(
            eq(analysisId), anyString()))
            .thenReturn(Optional.empty());

    List<AnalysisMetric> savedMetrics = new ArrayList<>();

    when(metricRepository.save(any(AnalysisMetric.class)))
            .thenAnswer(invocation -> {
                AnalysisMetric metric = invocation.getArgument(0);
                savedMetrics.add(metric);
                return metric;
            });

    when(metricRepository.findByAnalysisIdOrderByCreatedAtDesc(analysisId))
            .thenReturn(List.of());

    analysisMetricService.syncSonarQubeMetrics(
            analysisId, userId, "project-key");

    assertEquals(3, savedMetrics.size());

    assertEquals("BUGS", savedMetrics.get(0).getMetricKey());
    assertEquals("5", savedMetrics.get(0).getMetricValue());
    assertEquals(MetricType.NUMERIC, savedMetrics.get(0).getMetricType());

    assertEquals("COVERAGE", savedMetrics.get(1).getMetricKey());
    assertEquals("85.5", savedMetrics.get(1).getMetricValue());
    assertEquals(MetricType.NUMERIC, savedMetrics.get(1).getMetricType());

    assertEquals("SECURITY_RATING", savedMetrics.get(2).getMetricKey());
    assertEquals("2", savedMetrics.get(2).getMetricValue());
    assertEquals(MetricType.RATING, savedMetrics.get(2).getMetricType());
}

}
