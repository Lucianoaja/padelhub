package com.padelhub.controller;

import com.padelhub.repository.AppUserRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.MembershipPlanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Calls the real endpoints (controller -> service -> H2 with the demo data) and checks
 * the status codes and the error body. @Transactional rolls back every test, so they don't affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiIntegrationTest {

    private final MockMvc mockMvc;
    private final MembershipPlanRepository planRepository;
    private final CourtRepository courtRepository;
    private final AppUserRepository userRepository;

    @Autowired
    ApiIntegrationTest(MockMvc mockMvc, MembershipPlanRepository planRepository, CourtRepository courtRepository,
                       AppUserRepository userRepository) {
        this.mockMvc = mockMvc;
        this.planRepository = planRepository;
        this.courtRepository = courtRepository;
        this.userRepository = userRepository;
    }

    private Long basicPlanId() {
        return planRepository.findByName("Basic").orElseThrow().getId();
    }

    // ---------- members ----------

    @Test
    void registerMember_asReceptionist_returns201WithNextCodeAndNoPassword() throws Exception {
        String body = """
                {"username": "newplayer", "password": "secret123", "fullName": "New Player",
                 "email": "new@padelhub.test", "phone": "+34 600 111 222", "planId": %d}
                """.formatted(basicPlanId());

        mockMvc.perform(post("/api/members").header("X-Username", "reception")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberCode").value("MEM-0007"))
                .andExpect(jsonPath("$.username").value("newplayer"))
                .andExpect(jsonPath("$.planName").value("Basic"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void listMembers_asMember_returns403WithCleanErrorBody() throws Exception {
        mockMvc.perform(get("/api/members").header("X-Username", "member1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Role MEMBER is not allowed to see the member list"))
                .andExpect(jsonPath("$.path").value("/api/members"));
    }

    // ---------- who is acting ----------

    @Test
    void request_withoutUsernameHeader_returns401() throws Exception {
        mockMvc.perform(get("/api/members"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("X-Username")));
    }

    // ---------- plans and courts ----------

    @Test
    void createPlan_asManager_returns201() throws Exception {
        String body = """
                {"name": "Gold", "monthlyFee": 99.90, "monthlyBookingQuota": 30,
                 "advanceBookingDays": 21, "discountPercent": 15}
                """;

        mockMvc.perform(post("/api/plans").header("X-Username", "manager")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Gold"))
                .andExpect(jsonPath("$.discountPercent").value(15.00));
    }

    // ---------- users (admin) ----------

    // ---------- generic errors ----------
}
