package com.padelhub.controller;

import com.padelhub.dto.LoginRequest;
import com.padelhub.dto.UserResponse;
import com.padelhub.service.AppUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in for the web UI. It checks the password and says who the user is and which role they have,
 * so the UI can open the right screens. The API itself still trusts the X-Username header
 * (proper tokens and BCrypt passwords are the optional Spring Security phase).
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Sign-in", description = "Used by the web UI to check a username and password.")
public class AuthController {

    private final AppUserService userService;

    public AuthController(AppUserService userService) {
        this.userService = userService;
    }

    @PostMapping("/login")
    @Operation(summary = "Check a username and password and return the user with their role (public)")
    public UserResponse login(@Valid @RequestBody LoginRequest request) {
        return UserResponse.from(userService.login(request.username(), request.password()));
    }
}
