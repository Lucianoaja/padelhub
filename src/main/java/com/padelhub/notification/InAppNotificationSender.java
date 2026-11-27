package com.padelhub.notification;

import com.padelhub.model.AppUser;
import com.padelhub.model.Notification;
import com.padelhub.model.NotificationChannel;
import com.padelhub.model.Reservation;
import com.padelhub.repository.NotificationRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Saves the message in the notification table, where the user reads it at GET /api/me/notifications.
 * Saving it is delivering it, so it is marked as sent straight away.
 * The saved row is also how NotificationService knows a player has already been reminded.
 */
@Component
public class InAppNotificationSender implements NotificationSender {

    private final NotificationRepository notificationRepository;

    public InAppNotificationSender(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.IN_APP;
    }

    @Override
    public void send(AppUser recipient, String message, Reservation reservation) {
        LocalDateTime now = LocalDateTime.now();
        Notification notification = new Notification(recipient, getChannel(), message, now, reservation);
        notification.markAsSent(now);
        notificationRepository.save(notification);
    }
}
