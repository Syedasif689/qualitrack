
package com.qualitrack.controller;

import com.qualitrack.dto.request.LoginRequest;
import com.qualitrack.dto.request.RegisterRequest;
import com.qualitrack.dto.request.GoogleLoginRequest;
import com.qualitrack.dto.response.AuthResponse;

import com.qualitrack.service.AuthService;
import com.qualitrack.service.GoogleAuthService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final GoogleAuthService googleAuthService;

    public AuthController(
            AuthService authService,
            GoogleAuthService googleAuthService) {

        this.authService = authService;
        this.googleAuthService = googleAuthService;
    }

    // REGISTER
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(authService.register(request));
    }

    // NORMAL LOGIN
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {

        return ResponseEntity.ok(authService.login(request));
    }

    // GOOGLE LOGIN
    @PostMapping("/google")
    public ResponseEntity<AuthResponse> googleLogin(
            @Valid @RequestBody GoogleLoginRequest request) {

        return ResponseEntity.ok(
                googleAuthService.login(request.credential())
        );
    }
}
