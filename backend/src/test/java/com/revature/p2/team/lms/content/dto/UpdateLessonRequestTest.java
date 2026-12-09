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

class UpdateLessonRequestTest {

    private UpdateLessonRequest request;

    @BeforeEach
    void setUp() {
        request = new UpdateLessonRequest();
    }

    // ---------------------------------------------------------------
    // Constructor coverage
    // ---------------------------------------------------------------
    @Test
    @DisplayName("Default constructor creates non-null instance with default field values")
    void defaultConstructor_createsInstance() {
        assertNotNull(request);
        assertNull(request.getTitle());
        assertNull(request.getDescription());
        assertFalse(request.isRequired(), "boolean field should default to false");
    }

    // ---------------------------------------------------------------
    // Title
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setTitle/getTitle round-trip")
    void title_setAndGet() {
        request.setTitle("Updated Lesson Title");
        assertEquals("Updated Lesson Title", request.getTitle());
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
    // required (primitive boolean)
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setRequired(true)/isRequired round-trip")
    void required_setTrue() {
        request.setRequired(true);
        assertTrue(request.isRequired());
    }

    @Test
    @DisplayName("setRequired(false)/isRequired round-trip")
    void required_setFalse() {
        request.setRequired(true);
        request.setRequired(false);
        assertFalse(request.isRequired());
    }

    @Test
    @DisplayName("required defaults to false when untouched")
    void required_defaultIsFalse() {
        assertFalse(request.isRequired());
    }

    // ---------------------------------------------------------------
    // Full object population
    // ---------------------------------------------------------------
    @Test
    @DisplayName("All fields populated and retrieved correctly")
    void allFields_populated() {
        request.setTitle("Lesson X");
        request.setDescription("Description X");
        request.setRequired(true);

        assertEquals("Lesson X", request.getTitle());
        assertEquals("Description X", request.getDescription());
        assertTrue(request.isRequired());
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

            Set<ConstraintViolation<UpdateLessonRequest>> violations = validator.validate(request);
            assertTrue(violations.isEmpty(), "Expected no violations for a valid request");
        }
    }

    @Test
    @DisplayName("Validation: blank title triggers a violation on 'title'")
    void validation_blankTitle_violation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("   ");

            Set<ConstraintViolation<UpdateLessonRequest>> violations = validator.validate(request);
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

            Set<ConstraintViolation<UpdateLessonRequest>> violations = validator.validate(request);
            assertTrue(violations.stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("title")));
        }
    }
}