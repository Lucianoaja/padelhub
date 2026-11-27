package com.padelhub.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * A message for a user, for example a reminder the day before a reservation.
 */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "recipient_user_id", nullable = false)
    private AppUser recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "scheduled_for", nullable = false)
    private LocalDateTime scheduledFor;

    // Stays empty until the notification is actually sent
    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "read_flag", nullable = false)
    private boolean read;

    // Optional: not every notification is about a reservation
    @ManyToOne
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    protected Notification() {
    }

    public Notification(AppUser recipient, NotificationChannel channel, String message,
                        LocalDateTime scheduledFor, Reservation reservation) {
        this.recipient = recipient;
        this.channel = channel;
        this.message = message;
        this.scheduledFor = scheduledFor;
        this.reservation = reservation;
        this.read = false;
    }

    public void markAsSent(LocalDateTime when) {
        this.sentAt = when;
    }

    public void markAsRead() {
        this.read = true;
    }

    public Long getId() {
        return id;
    }

    public AppUser getRecipient() {
        return recipient;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getScheduledFor() {
        return scheduledFor;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public boolean isRead() {
        return read;
    }

    public Reservation getReservation() {
        return reservation;
    }
}
