package com.padelhub.controller;

import com.padelhub.model.Court;
import com.padelhub.repository.CoachRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.MemberRepository;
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
import java.util.Arrays;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 5 end to end: coaches, lessons, clinics and attendance through the real endpoints and the demo data.
 * Demo lessons used here: coach1 (Carlos Ruiz, 30.00/h) teaches member1 on "Indoor 2" in two days at 11:00;
 * coach2 (Marta Vidal, 25.00/h) has a clinic on "Indoor 4" in three days at 17:00 with 3 of 4 places taken,
 * and taught member3 yesterday at 17:00 on "Indoor 4" without marking attendance yet.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LessonApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CourtRepository courtRepository;
    private final CoachRepository coachRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;

    private final LocalDate today = LocalDate.now();

    @Autowired
    LessonApiIntegrationTest(MockMvc mockMvc, CourtRepository courtRepository, CoachRepository coachRepository,
                             MemberRepository memberRepository, ReservationRepository reservationRepository) {
        this.mockMvc = mockMvc;
        this.courtRepository = courtRepository;
        this.coachRepository = coachRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
    }

    // ---------- helpers ----------

    private Court court(String name) {
        return courtRepository.findAll().stream().filter(court -> court.getName().equals(name)).findFirst()
                .orElseThrow();
    }

    private Long coachId(String username) {
        return coachRepository.findByUserUsername(username).orElseThrow().getId();
    }

    private Long memberId(String memberCode) {
        return memberRepository.findByMemberCode(memberCode).orElseThrow().getId();
    }

    /** The id of the reservation that starts at this time on this court. */
    private Long reservationAt(String courtName, LocalDateTime start) {
        return reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(court(courtName), start, start)
                .get(0).getId();
    }

    private Long seedClinic() {
        return reservationAt("Indoor 4", today.plusDays(3).atTime(17, 0));
    }

    private Long yesterdaysLesson() {
        return reservationAt("Indoor 4", today.minusDays(1).atTime(17, 0));
    }

    private ResultActions createLesson(String username, String type, String courtName, LocalDateTime start,
                                       String coachUsername, Long... memberIds) throws Exception {
        String body = """
                {"type": "%s", "courtId": %d, "startTime": "%s", "coachId": %d, "playerMemberIds": %s}
                """.formatted(type, court(courtName).getId(), start, coachId(coachUsername),
                Arrays.toString(memberIds));
        return mockMvc.perform(post("/api/lessons").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions join(String username, Long lessonId, Long memberId) throws Exception {
        return mockMvc.perform(post("/api/lessons/" + lessonId + "/players").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content("{\"memberId\": " + memberId + "}"));
    }

    private ResultActions markAttendance(String username, Long reservationId, String status) throws Exception {
        return mockMvc.perform(patch("/api/reservations/" + reservationId + "/attendance")
                .header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    // ---------- coaches ----------

    @Test
    void registerCoach_asAdmin_returns201_andTheNewCoachCanCreateTheirOwnClinic() throws Exception {
        String body = """
                {"username": "coach3", "password": "coach123", "fullName": "Nuria Prieto",
                 "email": "nuria@padelhub.test", "level": "Beginner", "hourlyRate": 22}
                """;

        mockMvc.perform(post("/api/coaches").header("X-Username", "admin")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Nuria Prieto"))
                .andExpect(jsonPath("$.hourlyRate").value(22.00));

        createLesson("coach3", "GROUP_CLINIC", "Indoor 3", today.plusDays(1).atTime(8, 0), "coach3")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coachName").value("Nuria Prieto"));
    }

    // ---------- creating lessons ----------

    @Test
    void createPrivateLesson_asReceptionist_returns201WithTheCoachsPrice() throws Exception {
        createLesson("reception", "PRIVATE_LESSON", "Indoor 3", today.plusDays(1).atTime(8, 0), "coach1",
                memberId("MEM-0002"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("Private lesson"))
                .andExpect(jsonPath("$.coachName").value("Carlos Ruiz"))
                .andExpect(jsonPath("$.maxPlayers").value(2))
                .andExpect(jsonPath("$.totalPrice").value(45.00))
                .andExpect(jsonPath("$.players[0].memberCode").value("MEM-0002"))
                .andExpect(jsonPath("$.players[0].shareAmount").value(45.00));
    }

    // ---------- joining a clinic ----------

    @Test
    void joinClinic_takesTheLastPlace_thenTheClinicIsFullAndNoLongerListed() throws Exception {
        Long clinicId = seedClinic();
        mockMvc.perform(get("/api/lessons/clinics"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].placesTaken").value(3))
                .andExpect(jsonPath("$[0].placesLeft").value(1));

        join("member2", clinicId, memberId("MEM-0002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players", hasSize(4)))
                .andExpect(jsonPath("$.players[3].shareAmount").value(20.00))
                .andExpect(jsonPath("$.totalPrice").value(80.00));

        mockMvc.perform(get("/api/lessons/clinics")).andExpect(jsonPath("$", hasSize(0)));
        join("member3", clinicId, memberId("MEM-0003"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Group clinic " + clinicId + " is full: all 4 places are taken"));
    }

    // ---------- attendance ----------

    @Test
    void attendance_coachMarksTheirLessonCompleted_andCannotMarkItTwice() throws Exception {
        Long lessonId = yesterdaysLesson();

        markAttendance("coach2", lessonId, "COMPLETED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        markAttendance("coach2", lessonId, "NO_SHOW")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Attendance can only be marked once")));
    }

    // ---------- moving lessons ----------

    // ---------- the coach's own list ----------
}
