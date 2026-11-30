package com.fitness.nosql_lab1.rest;

import com.fitness.nosql_lab1.dtos.AuthDto;
import com.fitness.nosql_lab1.services.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthDto.AuthResponse> register(
            @RequestBody AuthDto.RegisterRequest request,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request, node));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDto.AuthResponse> login(
            @RequestBody AuthDto.LoginRequest request,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(authService.login(request, node));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(Authentication authentication) {
        if (authentication != null && authentication.getCredentials() instanceof String token) {
            authService.logout(token);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDto.SessionInfo> getCurrentUser(Authentication authentication) {
        String token = (String) authentication.getCredentials();
        return authService.validateToken(token)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
