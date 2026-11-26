package com.padelhub.controller;

import com.padelhub.model.Court;
import com.padelhub.model.Reservation;
import com.padelhub.repository.AppUserRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.ReservationRepository;
import com.padelhub.repository.SlotHoldRepository;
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
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 4 end to end: timetable, holds, bookings and reservations through the real endpoints and the demo data.
 * Demo data used here: tomorrow member1-4 play on "Indoor 1" at 18:30, member1 has a cancelled booking on
 * "Indoor 3" at 20:00, and "Outdoor 2" is in maintenance. @Transactional rolls every test back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookingApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CourtRepository courtRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final SlotHoldRepository slotHoldRepository;
    private final AppUserRepository userRepository;

    private final LocalDate tomorrow = LocalDate.now().plusDays(1);

    @Autowired
    BookingApiIntegrationTest(MockMvc mockMvc, CourtRepository courtRepository, MemberRepository memberRepository,
                              ReservationRepository reservationRepository, SlotHoldRepository slotHoldRepository,
                              AppUserRepository userRepository) {
        this.mockMvc = mockMvc;
        this.courtRepository = courtRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.slotHoldRepository = slotHoldRepository;
        this.userRepository = userRepository;
    }

    // ---------- helpers ----------

    private Court court(String name) {
        return courtRepository.findAll().stream().filter(court -> court.getName().equals(name)).findFirst()
                .orElseThrow();
    }

    private Long memberId(String memberCode) {
        return memberRepository.findByMemberCode(memberCode).orElseThrow().getId();
    }

    private ResultActions book(String username, String courtName, LocalDateTime start, Long... memberIds)
            throws Exception {
        // Arrays.toString gives "[1, 2]", which is also a JSON array
        String body = """
                {"courtId": %d, "startTime": "%s", "playerMemberIds": %s}
                """.formatted(court(courtName).getId(), start, Arrays.toString(memberIds));
        return mockMvc.perform(post("/api/bookings").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions hold(String username, String courtName, LocalDateTime start) throws Exception {
        String body = """
                {"courtId": %d, "startTime": "%s"}
                """.formatted(court(courtName).getId(), start);
        return mockMvc.perform(post("/api/bookings/holds").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions timetable(String courtName, LocalDate date) throws Exception {
        return mockMvc.perform(get("/api/courts/" + court(courtName).getId() + "/slots")
                .param("date", date.toString()));
    }

    // ---------- timetable ----------

    @Test
    void timetable_isPublicAndShowsTheDemoBooking() throws Exception {
        timetable("Indoor 1", tomorrow)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].startTime").value(tomorrow + "T08:00:00"))
                .andExpect(jsonPath("$[0].status").value("FREE"))
                .andExpect(jsonPath("$[7].startTime").value(tomorrow + "T18:30:00"))
                .andExpect(jsonPath("$[7].status").value("BOOKED"));
    }

    // ---------- booking ----------

    @Test
    void book_member1WithMember2_returns201AndSplitsTheCourtPrice() throws Exception {
        // 08:00 is off-peak: 24.00 minus member1's 5% Standard discount = 22.80, so 11.40 each
        book("member1", "Indoor 2", tomorrow.atTime(8, 0), memberId("MEM-0001"), memberId("MEM-0002"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("Court booking"))
                .andExpect(jsonPath("$.courtName").value("Indoor 2"))
                .andExpect(jsonPath("$.endTime").value(tomorrow + "T09:30:00"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.createdBy").value("member1"))
                .andExpect(jsonPath("$.totalPrice").value(22.80))
                .andExpect(jsonPath("$.players", hasSize(2)))
                .andExpect(jsonPath("$.players[0].memberCode").value("MEM-0001"))
                .andExpect(jsonPath("$.players[0].shareAmount").value(11.40))
                .andExpect(jsonPath("$.players[1].shareAmount").value(11.40));

        timetable("Indoor 2", tomorrow).andExpect(jsonPath("$[0].status").value("BOOKED"));
    }

    @Test
    void book_slotThatIsAlreadyBooked_returns409() throws Exception {
        book("member1", "Indoor 1", tomorrow.atTime(18, 30), memberId("MEM-0001"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Court 'Indoor 1' already has a court booking on "
                        + tomorrow + " from 18:30 to 20:00"));
    }

    // ---------- slot hold ----------

    @Test
    void hold_blocksOtherUsersUntilTheHolderBooks_andBookingReleasesIt() throws Exception {
        LocalDateTime start = tomorrow.atTime(9, 30);

        hold("member1", "Indoor 3", start)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.heldBy").value("member1"))
                .andExpect(jsonPath("$.expiresAt").exists());

        // everyone can see the hold (read-only) and when it ends, but not who holds it
        timetable("Indoor 3", tomorrow)
                .andExpect(jsonPath("$[1].status").value("HELD"))
                .andExpect(jsonPath("$[1].heldUntil").exists());

        hold("member2", "Indoor 3", start)
                .andExpect(status().isConflict());
        book("member2", "Indoor 3", start, memberId("MEM-0002"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("is being booked by another user until")));

        book("member1", "Indoor 3", start, memberId("MEM-0001"))
                .andExpect(status().isCreated());
        assertThat(slotHoldRepository.count()).isZero();
        timetable("Indoor 3", tomorrow).andExpect(jsonPath("$[1].status").value("BOOKED"));
    }

    // ---------- rescheduling ----------

    @Test
    void reschedule_receptionistMovesTheDemoBooking_keepingItsPrice() throws Exception {
        Reservation demoBooking = reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(
                court("Indoor 1"), tomorrow.atTime(18, 30), tomorrow.atTime(18, 30)).get(0);
        String body = """
                {"courtId": %d, "startTime": "%s"}
                """.formatted(court("Indoor 4").getId(), tomorrow.atTime(21, 30));

        mockMvc.perform(put("/api/bookings/" + demoBooking.getId() + "/slot").header("X-Username", "reception")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courtName").value("Indoor 4"))
                .andExpect(jsonPath("$.startTime").value(tomorrow + "T21:30:00"))
                .andExpect(jsonPath("$.endTime").value(tomorrow + "T23:00:00"))
                .andExpect(jsonPath("$.totalPrice").value(28.50))
                .andExpect(jsonPath("$.players", hasSize(4)));

        timetable("Indoor 1", tomorrow).andExpect(jsonPath("$[7].status").value("FREE"));
    }

    // ---------- reading reservations ----------
}
