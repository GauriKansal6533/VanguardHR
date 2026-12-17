package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.AuthResponse;
import com.gauri.vanguard_hr.dto.LoginRequest;
import com.gauri.vanguard_hr.dto.SignupRequest;
import com.gauri.vanguard_hr.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse signup(@Valid @RequestBody SignupRequest request) {
        return authService.signup(request);
    }
}