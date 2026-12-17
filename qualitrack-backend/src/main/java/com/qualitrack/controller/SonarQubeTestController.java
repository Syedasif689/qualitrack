
package com.qualitrack.controller;

import com.qualitrack.analysis.tools.SonarQubeService;
import com.qualitrack.dto.response.SonarQubeMetricsResponse;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/sonarqube")
public class SonarQubeTestController {

    private final SonarQubeService sonarQubeService;

    public SonarQubeTestController(SonarQubeService sonarQubeService) {
        this.sonarQubeService = sonarQubeService;
    }

    @GetMapping("/project")
    public Map getProjectDetails(
            @RequestParam(defaultValue = "qualitrack-test") String projectKey) {

        return sonarQubeService.getProjectDetails(projectKey);
    }

    @GetMapping("/measures")
    public SonarQubeMetricsResponse getProjectMeasures(
            @RequestParam(defaultValue = "qualitrack-test") String projectKey) {

        return sonarQubeService.getProjectMeasures(projectKey);
    }
}
