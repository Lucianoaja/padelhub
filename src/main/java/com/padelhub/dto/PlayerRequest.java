package com.padelhub.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * The member who joins a group clinic. A member sends their own id (see GET /api/members/me).
 */
public record PlayerRequest(@NotNull @Positive Long memberId) {
}
