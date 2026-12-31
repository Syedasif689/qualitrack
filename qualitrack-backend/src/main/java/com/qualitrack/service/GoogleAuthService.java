
package com.qualitrack.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

import com.qualitrack.dto.response.AuthResponse;
import com.qualitrack.entity.Role;
import com.qualitrack.entity.User;
import com.qualitrack.repository.UserRepository;
import com.qualitrack.security.JwtService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.UUID;

@Service
public class GoogleAuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final GoogleIdTokenVerifier verifier;

    public GoogleAuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${google.client.id}") String clientId) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;

        this.verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance()
        )
                .setAudience(Collections.singletonList(clientId))
                .build();
    }

    // GOOGLE LOGIN
    public AuthResponse login(String credential) {

        try {
            GoogleIdToken idToken = verifier.verify(credential);

            if (idToken == null) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid Google ID token"
                );
            }

            GoogleIdToken.Payload payload = idToken.getPayload();

            String email = payload.getEmail();

            if (email == null || !Boolean.TRUE.equals(
                    payload.getEmailVerified())) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Google email is not verified"
                );
            }

            final String normalizedEmail =
                    email.trim().toLowerCase();

            User user = userRepository.findByEmail(normalizedEmail)
                    .orElseGet(() -> createGoogleUser(
                            normalizedEmail,
                            (String) payload.get("name")
                    ));

            String token = jwtService.generateToken(user);

            return new AuthResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getRole().name(),
                    token,
                    "Google login successful"
            );

        } catch (IOException | GeneralSecurityException e) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Google authentication failed"
            );
        }
    }

    // CREATE NEW GOOGLE USER
    private User createGoogleUser(String email, String name) {

        User user = new User();

        user.setFullName(
                name != null && !name.isBlank()
                        ? name
                        : email.substring(0, email.indexOf("@"))
        );

        user.setEmail(email);

        // Generate a random password for Google-only accounts.
        user.setPassword(
                passwordEncoder.encode(UUID.randomUUID().toString())
        );

        user.setRole(Role.USER);

        return userRepository.save(user);
    }
}
