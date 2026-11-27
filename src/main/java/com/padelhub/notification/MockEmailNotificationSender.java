package com.padelhub.notification;

import com.padelhub.model.AppUser;
import com.padelhub.model.NotificationChannel;
import com.padelhub.model.Reservation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Pretends to send an email: it only writes a log line. The project sends no real email;
 * this class shows that another channel is just another implementation of NotificationSender.
 */
@Component
public class MockEmailNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(MockEmailNotificationSender.class);

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.EMAIL_MOCK;
    }

    @Override
    public void send(AppUser recipient, String message, Reservation reservation) {
        log.info("[{}] Email sent to {} <{}>: {}", getChannel(), recipient.getFullName(), recipient.getEmail(),
                message);
    }
}
