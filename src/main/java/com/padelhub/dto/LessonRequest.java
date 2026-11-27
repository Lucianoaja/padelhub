package com.padelhub.dto;

import com.padelhub.model.LessonType;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A new lesson, for example:
 * {"type": "PRIVATE_LESSON", "courtId": 2, "startTime": "2026-12-01T11:00", "coachId": 1, "playerMemberIds": [3]}.
 * A private lesson needs 1-2 students; a group clinic can start with 0-4 players and members join later.
 */
public record LessonRequest(
        @NotNull LessonType type,
        @NotNull @Positive Long courtId,
        @NotNull @Future LocalDateTime startTime,
        @NotNull @Positive Long coachId,
        @NotNull @Size(max = 4) List<@NotNull @Positive Long> playerMemberIds) {
}
