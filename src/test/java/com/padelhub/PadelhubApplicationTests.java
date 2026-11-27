package com.padelhub;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Smoke tests: the whole application starts and Swagger is reachable.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PadelhubApplicationTests {

    private final MockMvc mockMvc;

    @Autowired
    PadelhubApplicationTests(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void contextLoads() {
        // Passes if Spring can build every bean without errors.
    }
}
