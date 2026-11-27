package com.padelhub.service;

import com.padelhub.exception.NotificationNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Notification;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;
import com.padelhub.model.Role;
import com.padelhub.notification.NotificationSender;
import com.padelhub.repository.NotificationRepository;
import com.padelhub.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Reminders and the in-app notifications users read. ReminderScheduler calls sendReminders() every 10 minutes;
 * the RECEPTIONIST or MANAGER can also run it at once. Every user sees and marks only their own notifications.
 */
@Service
public class NotificationService {

    public static final int REMINDER_HOURS_AHEAD = 24;

    private final ReservationRepository reservationRepository;
    private final NotificationRepository notificationRepository;
    // Spring passes every NotificationSender bean: InAppNotificationSender and MockEmailNotificationSender
    private final List<NotificationSender> senders;

    public NotificationService(ReservationRepository reservationRepository,
                               NotificationRepository notificationRepository, List<NotificationSender> senders) {
        this.reservationRepository = reservationRepository;
        this.notificationRepository = notificationRepository;
        this.senders = senders;
    }

    /**
     * Every player of a confirmed reservation that starts within the next 24 hours gets one reminder through
     * every sender. A player who already has a notification about that reservation is skipped, so running
     * the job every 10 minutes never reminds anyone twice. Returns how many players were reminded.
     */
    @Transactional
    public int sendReminders(LocalDateTime now) {
        List<Reservation> upcoming = reservationRepository.findByStatusAndStartTimeBetweenOrderByStartTime(
                ReservationStatus.CONFIRMED, now, now.plusHours(REMINDER_HOURS_AHEAD));
        int reminded = 0;
        for (Reservation reservation : upcoming) {
            for (PlayerShare share : reservation.getPlayers()) {
                AppUser player = share.getMember().getUser();
                if (!notificationRepository.existsByRecipientAndReservation(player, reservation)) {
                    remind(player, reservation);
                    reminded++;
                }
            }
        }
        return reminded;
    }

    /** Runs the reminder job now instead of waiting for the next 10-minute run, e.g. for a demo. */
    @Transactional
    public int runRemindersNow(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "run the reminder job", Role.RECEPTIONIST, Role.MANAGER);
        return sendReminders(LocalDateTime.now());
    }

    /** Newest first. Nobody needs a role check here: every user only ever gets their own notifications. */
    public List<Notification> getMyNotifications(AppUser currentUser) {
        return notificationRepository.findByRecipientUsernameOrderByScheduledForDescIdDesc(currentUser.getUsername());
    }

    @Transactional
    public Notification markAsRead(Long id, AppUser currentUser) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException("Notification " + id + " not found"));
        if (!notification.getRecipient().isSameUserAs(currentUser)) {
            throw new UnauthorizedActionException("You can only read your own notifications");
        }
        notification.markAsRead();
        return notificationRepository.save(notification);
    }

    private void remind(AppUser player, Reservation reservation) {
        String message = "Reminder: your " + reservation.getDisplayName().toLowerCase() + " on "
                + reservation.getCourt().getName() + " starts on " + reservation.getStartTime().toLocalDate()
                + " at " + reservation.getStartTime().toLocalTime();
        for (NotificationSender sender : senders) {
            sender.send(player, message, reservation);
        }
    }
}
