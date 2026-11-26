package com.padelhub.dto;

import com.padelhub.model.Lesson;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Any kind of reservation: court booking, private lesson or group clinic.
 * coachName is only filled in for lessons.
 */
public record ReservationResponse(Long id, String type, Long courtId, String courtName, LocalDateTime startTime,
                                  LocalDateTime endTime, ReservationStatus status, BigDecimal totalPrice,
                                  String createdBy, String coachName, int maxPlayers, List<PlayerResponse> players) {

    public static ReservationResponse from(Reservation reservation) {
        String coachName = null;
        if (reservation instanceof Lesson lesson) {
            coachName = lesson.getCoach().getUser().getFullName();
        }
        List<PlayerResponse> players = reservation.getPlayers().stream().map(PlayerResponse::from).toList();

        return new ReservationResponse(reservation.getId(), reservation.getDisplayName(),
                reservation.getCourt().getId(), reservation.getCourt().getName(), reservation.getStartTime(),
                reservation.getEndTime(), reservation.getStatus(), reservation.getTotalPrice(),
                reservation.getCreatedBy().getUsername(), coachName, reservation.getMaxPlayers(), players);
    }
}
