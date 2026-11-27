package com.padelhub.notification;

import com.padelhub.model.AppUser;
import com.padelhub.model.NotificationChannel;
import com.padelhub.model.Reservation;

/**
 * A way of telling a user something. NotificationService sends every reminder through every sender
 * (Spring gives it all the beans that implement this interface), so a new channel is just a new class.
 */
public interface NotificationSender {

    NotificationChannel getChannel();

    /** Delivers the message to the recipient. reservation is the reservation it is about. */
    void send(AppUser recipient, String message, Reservation reservation);
}
