package com.qualitrack.dto.request;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest(

        @NotBlank(message = "Google ID token is required")
        String credential

) {
}