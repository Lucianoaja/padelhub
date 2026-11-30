package com.padelhub.controller;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The web UI (src/main/resources/static) and the small endpoints it needs: sign-in and finding a friend
 * by member code. The UI is just another client of the same API, so it gets the same error bodies.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WebUiApiIntegrationTest {

    private final MockMvc mockMvc;

    @Autowired
    WebUiApiIntegrationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void signInPage_isServedBySpringBoot() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PadelHub")));
    }

    @Test
    void login_wrongPassword_returns401WithCleanErrorBody() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"manager\", \"password\": \"not-the-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Wrong username or password"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void findByCode_memberLooksUpAFriend_getsOnlyCodeAndName() throws Exception {
        mockMvc.perform(get("/api/members/by-code/MEM-0002").header("X-Username", "member1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCode").value("MEM-0002"))
                .andExpect(jsonPath("$.fullName").value("Pablo Navarro"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist());
    }
}
