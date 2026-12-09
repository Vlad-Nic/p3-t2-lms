package com.revature.p2.team.lms.content.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UpdateModuleRequestTest {

    private UpdateModuleRequest request;

    @BeforeEach
    void setUp() {
        request = new UpdateModuleRequest();
    }

    // ---------------------------------------------------------------
    // Constructor coverage
    // ---------------------------------------------------------------
    @Test
    @DisplayName("Default constructor creates non-null instance with null fields")
    void defaultConstructor_createsInstance() {
        assertNotNull(request);
        assertNull(request.getTitle());
        assertNull(request.getDescription());
    }

    // ---------------------------------------------------------------
    // Title
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setTitle/getTitle round-trip")
    void title_setAndGet() {
        request.setTitle("Updated Module Title");
        assertEquals("Updated Module Title", request.getTitle());
    }

    @Test
    @DisplayName("setTitle accepts null")
    void title_setNull() {
        request.setTitle("value");
        request.setTitle(null);
        assertNull(request.getTitle());
    }

    @Test
    @DisplayName("setTitle accepts empty string")
    void title_setEmpty() {
        request.setTitle("");
        assertEquals("", request.getTitle());
    }

    // ---------------------------------------------------------------
    // Description
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setDescription/getDescription round-trip")
    void description_setAndGet() {
        request.setDescription("Updated description");
        assertEquals("Updated description", request.getDescription());
    }

    @Test
    @DisplayName("setDescription accepts null")
    void description_setNull() {
        request.setDescription("value");
        request.setDescription(null);
        assertNull(request.getDescription());
    }

    @Test
    @DisplayName("setDescription accepts empty string")
    void description_setEmpty() {
        request.setDescription("");
        assertEquals("", request.getDescription());
    }

    // ---------------------------------------------------------------
    // Full object population
    // ---------------------------------------------------------------
    @Test
    @DisplayName("All fields populated and retrieved correctly")
    void allFields_populated() {
        request.setTitle("Module Z");
        request.setDescription("Description Z");

        assertEquals("Module Z", request.getTitle());
        assertEquals("Description Z", request.getDescription());
    }

    // ---------------------------------------------------------------
    // Jakarta Validation (optional — requires a validation provider
    // such as Hibernate Validator on the test classpath)
    // ---------------------------------------------------------------
    @Test
    @DisplayName("Validation: valid request produces no violations")
    void validation_validRequest_noViolations() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("Valid Title");

            Set<ConstraintViolation<UpdateModuleRequest>> violations = validator.validate(request);
            assertTrue(violations.isEmpty(), "Expected no violations for a valid request");
        }
    }

    @Test
    @DisplayName("Validation: blank title triggers a violation on 'title'")
    void validation_blankTitle_violation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("   ");

            Set<ConstraintViolation<UpdateModuleRequest>> violations = validator.validate(request);
            assertFalse(violations.isEmpty());
            assertTrue(violations.stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("title")));
        }
    }

    @Test
    @DisplayName("Validation: null title triggers a violation on 'title'")
    void validation_nullTitle_violation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle(null);

            Set<ConstraintViolation<UpdateModuleRequest>> violations = validator.validate(request);
            assertTrue(violations.stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("title")));
        }
    }
}