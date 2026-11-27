package com.padelhub.controller;

import com.padelhub.model.Court;
import com.padelhub.model.Reservation;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.NotificationRepository;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 8 end to end: the reminder job and the in-app notifications members read.
 * The tests book "Indoor 2" in the next slot for member5 and member6, who have no other reservation in the
 * next 24 hours, so their reminders are always the ones these tests create. @Transactional rolls back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CourtRepository courtRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final NotificationRepository notificationRepository;

    @Autowired
    NotificationApiIntegrationTest(MockMvc mockMvc, CourtRepository courtRepository, MemberRepository memberRepository,
                                   ReservationRepository reservationRepository,
                                   NotificationRepository notificationRepository) {
        this.mockMvc = mockMvc;
        this.courtRepository = courtRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.notificationRepository = notificationRepository;
    }

    // ---------- helpers ----------

    private Court indoor2() {
        return courtRepository.findAll().stream().filter(court -> court.getName().equals("Indoor 2")).findFirst()
                .orElseThrow();
    }

    private Long memberId(String memberCode) {
        return memberRepository.findByMemberCode(memberCode).orElseThrow().getId();
    }

    /** The next slot that has not started yet, so it is always less than 24 hours away. */
    private LocalDateTime nextSlot() {
        LocalDateTime soon = LocalDateTime.now().plusMinutes(5);
        for (int day = 0; day <= 1; day++) {
            LocalDateTime slot = LocalDate.now().plusDays(day).atTime(8, 0);
            while (!slot.toLocalTime().isAfter(LocalTime.of(21, 30))) {
                if (slot.isAfter(soon)) {
                    return slot;
                }
                slot = slot.plusMinutes(90);
            }
        }
        throw new IllegalStateException("There is always a slot within the next day");
    }

    /** Reception books "Indoor 2" in the next slot for member5 and member6. */
    private Reservation bookSoonForMember5And6(LocalDateTime start) throws Exception {
        String body = """
                {"courtId": %d, "startTime": "%s", "playerMemberIds": [%d, %d]}
                """.formatted(indoor2().getId(), start, memberId("MEM-0005"), memberId("MEM-0006"));
        mockMvc.perform(post("/api/bookings").header("X-Username", "reception")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        return reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(indoor2(), start, start).get(0);
    }

    private ResultActions runReminders(String username) throws Exception {
        return mockMvc.perform(post("/api/notifications/reminders").header("X-Username", username));
    }

    private ResultActions myNotifications(String username) throws Exception {
        return mockMvc.perform(get("/api/me/notifications").header("X-Username", username));
    }

    private ResultActions markAsRead(String username, Long notificationId) throws Exception {
        return mockMvc.perform(patch("/api/me/notifications/" + notificationId + "/read")
                .header("X-Username", username));
    }

    // ---------- the reminder job ----------

    @Test
    void reminders_everyPlayerOfAReservationInTheNext24Hours_getsOneInAppReminder() throws Exception {
        LocalDateTime start = nextSlot();
        Reservation booking = bookSoonForMember5And6(start);

        runReminders("reception")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playersReminded", greaterThanOrEqualTo(2)));

        myNotifications("member5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].channel").value("IN_APP"))
                .andExpect(jsonPath("$[0].message").value("Reminder: your court booking on Indoor 2 starts on "
                        + start.toLocalDate() + " at " + start.toLocalTime()))
                .andExpect(jsonPath("$[0].reservationId").value(booking.getId()))
                .andExpect(jsonPath("$[0].read").value(false));
        myNotifications("member6").andExpect(jsonPath("$", hasSize(1)));
    }

    // ---------- reading notifications ----------

    @Test
    void markAsRead_member5ReadsTheirReminder() throws Exception {
        bookSoonForMember5And6(nextSlot());
        runReminders("reception");
        Long reminderId = notificationRepository.findByRecipientUsernameOrderByScheduledForDescIdDesc("member5")
                .get(0).getId();

        markAsRead("member5", reminderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        myNotifications("member5").andExpect(jsonPath("$[0].read").value(true));
    }
}
