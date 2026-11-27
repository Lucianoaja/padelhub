package com.padelhub.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 9: whatever the client gets wrong, the answer is the same clean JSON body
 * (timestamp, status, error, message, path) with a message that says what to fix. Never a stack trace.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ErrorHandlingApiIntegrationTest {

    private final MockMvc mockMvc;

    @Autowired
    ErrorHandlingApiIntegrationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /** Sends a JSON request, e.g. sendJson(post("/api/plans"), "manager", "{...}"). */
    private ResultActions sendJson(MockHttpServletRequestBuilder request, String username, String body)
            throws Exception {
        return mockMvc.perform(request.header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectBadRequest(ResultActions result, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(message));
    }

    // ---------- the error body ----------

    @Test
    void everyErrorBody_hasTimestampStatusErrorMessageAndPath_andNoStackTrace() throws Exception {
        mockMvc.perform(get("/api/reservations/9999").header("X-Username", "reception"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Reservation 9999 not found"))
                .andExpect(jsonPath("$.path").value("/api/reservations/9999"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    // ---------- bodies that cannot be read ----------

    @Test
    void unknownEnumValue_namesTheField() throws Exception {
        expectBadRequest(sendJson(patch("/api/reservations/6/attendance"), "coach2", "{\"status\": \"LATE\"}"),
                "'LATE' is not a valid value for 'status'");
    }

    // ---------- Bean Validation ----------

    // ---------- the request itself is wrong ----------
}
