package com.padelhub.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the Bean Validation annotations on the request DTOs without starting Spring.
 */
class RequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    /** Names of the fields that broke a rule, sorted so the assertions are easy to read. */
    private Set<String> invalidFields(Object request) {
        Set<String> fields = new TreeSet<>();
        for (ConstraintViolation<Object> violation : validator.validate(request)) {
            fields.add(violation.getPropertyPath().toString());
        }
        return fields;
    }

    @Test
    void createMemberRequest_withBadEmailBlankNameAndShortPassword_reportsThoseFields() {
        CreateMemberRequest request = new CreateMemberRequest("newplayer", "123", " ",
                "not-an-email", "+34 600 111 222", 1L);

        assertThat(invalidFields(request)).containsExactly("email", "fullName", "password");
    }

    @Test
    void bookingRequest_withValidData_hasNoErrors() {
        BookingRequest request = new BookingRequest(1L, LocalDateTime.now().plusDays(1), List.of(1L, 2L));

        assertThat(invalidFields(request)).isEmpty();
    }
}
