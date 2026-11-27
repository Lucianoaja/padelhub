package com.padelhub.controller;

import com.padelhub.model.Court;
import com.padelhub.repository.CoachRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.InvoiceRepository;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.MembershipPlanRepository;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 8 end to end: every money change ends up in the audit log, newest first, and only the manager reads it.
 * The demo data already has audit rows: the 4 payments reception recorded and member1's late-cancellation fee.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuditLogApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CourtRepository courtRepository;
    private final MembershipPlanRepository planRepository;
    private final MemberRepository memberRepository;
    private final CoachRepository coachRepository;
    private final ReservationRepository reservationRepository;
    private final InvoiceRepository invoiceRepository;

    private final LocalDate today = LocalDate.now();

    @Autowired
    AuditLogApiIntegrationTest(MockMvc mockMvc, CourtRepository courtRepository,
                               MembershipPlanRepository planRepository, MemberRepository memberRepository,
                               CoachRepository coachRepository, ReservationRepository reservationRepository,
                               InvoiceRepository invoiceRepository) {
        this.mockMvc = mockMvc;
        this.courtRepository = courtRepository;
        this.planRepository = planRepository;
        this.memberRepository = memberRepository;
        this.coachRepository = coachRepository;
        this.reservationRepository = reservationRepository;
        this.invoiceRepository = invoiceRepository;
    }

    // ---------- helpers ----------

    private Court court(String name) {
        return courtRepository.findAll().stream().filter(court -> court.getName().equals(name)).findFirst()
                .orElseThrow();
    }

    private ResultActions auditLog(String username) throws Exception {
        return mockMvc.perform(get("/api/audit-log").header("X-Username", username));
    }

    /** Sends a JSON request, e.g. withJson(put("/api/courts/1"), "manager", "{...}"). */
    private ResultActions withJson(MockHttpServletRequestBuilder request, String username, String body)
            throws Exception {
        return mockMvc.perform(request.header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // ---------- tests ----------

    @Test
    void changingACourtPrice_isAuditedWithTheOldAndTheNewPrice() throws Exception {
        Court indoor1 = court("Indoor 1");

        withJson(put("/api/courts/" + indoor1.getId()), "manager",
                "{\"name\": \"Indoor 1\", \"basePricePerSlot\": 26}")
                .andExpect(status().isOk());

        auditLog("manager")
                .andExpect(jsonPath("$[0].action").value("COURT_PRICE_CHANGED"))
                .andExpect(jsonPath("$[0].username").value("manager"))
                .andExpect(jsonPath("$[0].entityType").value("Court"))
                .andExpect(jsonPath("$[0].entityId").value(indoor1.getId()))
                .andExpect(jsonPath("$[0].oldValue").value("24.00"))
                .andExpect(jsonPath("$[0].newValue").value("26.00"));
    }

    @Test
    void auditLog_isOnlyForTheManager() throws Exception {
        auditLog("reception").andExpect(status().isForbidden());
        auditLog("admin").andExpect(status().isForbidden());
        auditLog("member1")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Role MEMBER is not allowed to see the audit log"));
    }
}
