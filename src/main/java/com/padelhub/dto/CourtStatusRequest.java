package com.padelhub.dto;

import com.padelhub.model.CourtStatus;
import jakarta.validation.constraints.NotNull;

public record CourtStatusRequest(@NotNull CourtStatus status) {
}
