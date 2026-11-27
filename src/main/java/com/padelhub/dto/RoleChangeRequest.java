package com.padelhub.dto;

import com.padelhub.model.Role;
import jakarta.validation.constraints.NotNull;

public record RoleChangeRequest(@NotNull Role role) {
}
