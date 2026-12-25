
package com.qualitrack.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GitHubAnalysisCallbackRequest(

        @NotNull
        Long analysisId,

        @NotBlank
        @Size(max = 255)
        String projectKey,

        @Size(max = 255)
        String taskId,

        @Size(max = 100)
        String language,

        @NotNull
        Boolean success,

        @Size(max = 2000)
        String failureReason
) {}
