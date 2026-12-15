package com.learning.ExpenseTracker.controller;

import com.learning.ExpenseTracker.dto.AuthResponse;
import com.learning.ExpenseTracker.dto.LoginRequest;
import com.learning.ExpenseTracker.dto.RegisterRequest;
import com.learning.ExpenseTracker.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(
        name = "Authentication",
        description = "Public endpoints for registering and logging in"
)
@SecurityRequirements // public: no bearer token required
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "Register", description = "Creates a new user account.")
    @PostMapping("/register")
    public ResponseEntity<String> register(
            @RequestBody @Valid RegisterRequest request) {

        userService.register(request);

        return new ResponseEntity<>(
                "User registered successfully.",
                HttpStatus.CREATED);
    }

    @Operation(summary = "Login", description = "Returns a JWT to send as 'Authorization: Bearer <token>'.")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @RequestBody @Valid LoginRequest request) {

        return ResponseEntity.ok(
                userService.login(request)
        );
    }
}
