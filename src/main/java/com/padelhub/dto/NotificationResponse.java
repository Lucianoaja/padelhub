package com.padelhub.dto;

import com.padelhub.model.Notification;
import com.padelhub.model.NotificationChannel;

import java.time.LocalDateTime;

/**
 * One in-app notification, e.g. a reminder the day before a reservation. reservationId can be empty.
 */
public record NotificationResponse(Long id, NotificationChannel channel, String message, LocalDateTime scheduledFor,
                                   LocalDateTime sentAt, boolean read, Long reservationId) {

    public static NotificationResponse from(Notification notification) {
        Long reservationId = null;
        if (notification.getReservation() != null) {
            reservationId = notification.getReservation().getId();
        }
        return new NotificationResponse(notification.getId(), notification.getChannel(), notification.getMessage(),
                notification.getScheduledFor(), notification.getSentAt(), notification.isRead(), reservationId);
    }
}
