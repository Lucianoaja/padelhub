package com.padelhub.exception;

import com.padelhub.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The handler methods that are hard to reach through the API (an unexpected error, a database refusal)
 * are called directly here, with a fake request.
 */
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bookings");

    @Test
    void unexpectedError_returns500WithoutAnyInternalDetail() {
        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(
                new IllegalStateException("table RESERVATION is locked by user sa"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message())
                .isEqualTo("Something went wrong on our side. Please try again later")
                .doesNotContain("RESERVATION");
    }
}
