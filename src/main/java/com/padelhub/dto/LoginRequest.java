package com.padelhub.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * What the sign-in screen sends, e.g. {"username": "member1", "password": "member123"}.
 */
public record LoginRequest(
        @NotBlank String username,
        @NotBlank String password) {
}
