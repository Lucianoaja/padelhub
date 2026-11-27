package com.padelhub.controller;

import com.padelhub.repository.CoachRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.InvoiceRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 7 end to end: coach payouts with the demo data. coach1 (Carlos Ruiz) taught member2 five days ago:
 * COMPLETED and fully paid (45.00). coach2 (Marta Vidal) taught member3 yesterday (37.50), but attendance
 * is not marked and nothing is paid yet. @Transactional rolls every test back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PayoutApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CoachRepository coachRepository;
    private final CourtRepository courtRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final InvoiceRepository invoiceRepository;

    // The last 30 days: they include both demo lessons that have already happened
    private final LocalDate periodStart = LocalDate.now().minusDays(30);
    private final LocalDate periodEnd = LocalDate.now();

    @Autowired
    PayoutApiIntegrationTest(MockMvc mockMvc, CoachRepository coachRepository, CourtRepository courtRepository,
                             MemberRepository memberRepository, ReservationRepository reservationRepository,
                             InvoiceRepository invoiceRepository) {
        this.mockMvc = mockMvc;
        this.coachRepository = coachRepository;
        this.courtRepository = courtRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.invoiceRepository = invoiceRepository;
    }

    // ---------- helpers ----------

    private Long coachId(String username) {
        return coachRepository.findByUserUsername(username).orElseThrow().getId();
    }

    private ResultActions createPayout(String username, Long coachId, LocalDate start, LocalDate end,
                                       String ruleType, String rate) throws Exception {
        String body = """
                {"coachId": %d, "periodStart": "%s", "periodEnd": "%s", "ruleType": "%s", "rate": %s}
                """.formatted(coachId, start, end, ruleType, rate);
        return mockMvc.perform(post("/api/payouts").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions createPayout(Long coachId, String ruleType, String rate) throws Exception {
        return createPayout("manager", coachId, periodStart, periodEnd, ruleType, rate);
    }

    // ---------- creating payouts ----------

    @Test
    void createPayout_sixtyPercentForCoach1_paysSixtyPercentOfTheirCompletedLesson() throws Exception {
        createPayout(coachId("coach1"), "PERCENTAGE", "60")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coachName").value("Carlos Ruiz"))
                .andExpect(jsonPath("$.periodStart").value(periodStart.toString()))
                .andExpect(jsonPath("$.periodEnd").value(periodEnd.toString()))
                .andExpect(jsonPath("$.ruleUsed").value("60% of lesson revenue"))
                .andExpect(jsonPath("$.amount").value(27.00));
    }

    // ---------- bad requests ----------

    // ---------- reading payouts ----------

    @Test
    void payouts_coach1SeesTheirOwn_butNotCoach2s() throws Exception {
        createPayout(coachId("coach1"), "PERCENTAGE", "60").andExpect(status().isCreated());

        mockMvc.perform(get("/api/me/payouts").header("X-Username", "coach1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].amount").value(27.00));
        mockMvc.perform(get("/api/coaches/" + coachId("coach1") + "/payouts").header("X-Username", "coach1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/coaches/" + coachId("coach2") + "/payouts").header("X-Username", "coach1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Coaches can only see their own payouts"));
    }
}
