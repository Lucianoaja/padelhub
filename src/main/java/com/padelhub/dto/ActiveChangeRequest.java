package com.padelhub.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Boolean instead of boolean so that a missing value is an error and not silently "false".
 */
public record ActiveChangeRequest(@NotNull Boolean active) {
}
