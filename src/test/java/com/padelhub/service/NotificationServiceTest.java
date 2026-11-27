package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;
import com.padelhub.notification.NotificationSender;
import com.padelhub.repository.NotificationRepository;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationSender inAppSender;
    @Mock
    private NotificationSender emailSender;

    private NotificationService notificationService;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 23, 20, 0);
    private final Member member1 = TestData.member("member1", "MEM-0001");
    private final Member member2 = TestData.member("member2", "MEM-0002");
    // @InjectMocks cannot build a List of senders, so the test builds the service itself, as Spring would
    @BeforeEach
    void createService() {
        notificationService = new NotificationService(reservationRepository, notificationRepository,
                List.of(inAppSender, emailSender));
    }

    /** A court booking on Indoor 1 tomorrow at 18:30 for member1 and member2. */
    private Reservation bookingTomorrowEvening() {
        Reservation booking = new CourtBooking(TestData.indoorCourt(), LocalDateTime.of(2026, 11, 24, 18, 30),
                member1.getUser());
        booking.addPlayer(new PlayerShare(member1, new BigDecimal("7.50")));
        booking.addPlayer(new PlayerShare(member2, new BigDecimal("7.50")));
        return booking;
    }

    private void givenUpcoming(Reservation... reservations) {
        when(reservationRepository.findByStatusAndStartTimeBetweenOrderByStartTime(ReservationStatus.CONFIRMED,
                now, now.plusHours(24))).thenReturn(List.of(reservations));
    }

    // ---------- the reminder job ----------

    @Test
    void sendReminders_remindsEveryPlayerThroughEverySender() {
        Reservation booking = bookingTomorrowEvening();
        givenUpcoming(booking);

        int reminded = notificationService.sendReminders(now);

        assertThat(reminded).isEqualTo(2);
        verify(inAppSender).send(eq(member1.getUser()), any(), eq(booking));
        verify(inAppSender).send(eq(member2.getUser()), any(), eq(booking));
        verify(emailSender).send(eq(member1.getUser()), any(), eq(booking));
        verify(emailSender).send(eq(member2.getUser()), any(), eq(booking));
    }

    @Test
    void sendReminders_neverRemindsAPlayerTwice() {
        Reservation booking = bookingTomorrowEvening();
        givenUpcoming(booking);
        // member1 already got their reminder in an earlier run of the job
        when(notificationRepository.existsByRecipientAndReservation(member1.getUser(), booking)).thenReturn(true);

        int reminded = notificationService.sendReminders(now);

        assertThat(reminded).isEqualTo(1);
        verify(inAppSender, never()).send(eq(member1.getUser()), any(), any());
        verify(inAppSender).send(eq(member2.getUser()), any(), eq(booking));
    }

    // ---------- reading notifications ----------
}
