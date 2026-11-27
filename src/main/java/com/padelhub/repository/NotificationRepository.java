package com.padelhub.repository;

import com.padelhub.model.AppUser;
import com.padelhub.model.Notification;
import com.padelhub.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** A user's notifications, newest first. The id breaks ties between notifications sent at the same moment. */
    List<Notification> findByRecipientUsernameOrderByScheduledForDescIdDesc(String username);

    /** True if this user already has a notification about this reservation, i.e. was already reminded. */
    boolean existsByRecipientAndReservation(AppUser recipient, Reservation reservation);
}
