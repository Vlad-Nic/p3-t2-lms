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

class CreateLessonRequestTest {

    private CreateLessonRequest request;

    @BeforeEach
    void setUp() {
        request = new CreateLessonRequest();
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
        assertNull(request.getCreatedBy());
    }

    // ---------------------------------------------------------------
    // Title
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setTitle/getTitle round-trip")
    void title_setAndGet() {
        request.setTitle("Intro to Java");
        assertEquals("Intro to Java", request.getTitle());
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
        request.setDescription("Covers variables and loops");
        assertEquals("Covers variables and loops", request.getDescription());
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
    // CreatedBy
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setCreatedBy/getCreatedBy round-trip")
    void createdBy_setAndGet() {
        request.setCreatedBy(42L);
        assertEquals(42L, request.getCreatedBy());
    }

    @Test
    @DisplayName("setCreatedBy accepts null")
    void createdBy_setNull() {
        request.setCreatedBy(1L);
        request.setCreatedBy(null);
        assertNull(request.getCreatedBy());
    }

    @Test
    @DisplayName("setCreatedBy accepts zero and negative values")
    void createdBy_edgeCases() {
        request.setCreatedBy(0L);
        assertEquals(0L, request.getCreatedBy());
        request.setCreatedBy(-1L);
        assertEquals(-1L, request.getCreatedBy());
    }

    // ---------------------------------------------------------------
    // Full object population
    // ---------------------------------------------------------------
    @Test
    @DisplayName("All fields populated and retrieved correctly")
    void allFields_populated() {
        request.setTitle("Lesson One");
        request.setDescription("Getting started");
        request.setRequired(true);
        request.setCreatedBy(99L);

        assertEquals("Lesson One", request.getTitle());
        assertEquals("Getting started", request.getDescription());
        assertTrue(request.isRequired());
        assertEquals(99L, request.getCreatedBy());
    }

    // ---------------------------------------------------------------
    // Jakarta Validation (optional but recommended given annotations)
    // ---------------------------------------------------------------
    @Test
    @DisplayName("Validation: valid request produces no violations")
    void validation_validRequest_noViolations() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("Valid Title");
            request.setCreatedBy(1L);

            Set<ConstraintViolation<CreateLessonRequest>> violations = validator.validate(request);
            assertTrue(violations.isEmpty(), "Expected no violations for a valid request");
        }
    }

    @Test
    @DisplayName("Validation: blank title triggers a violation on 'title'")
    void validation_blankTitle_violation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("   ");
            request.setCreatedBy(1L);

            Set<ConstraintViolation<CreateLessonRequest>> violations = validator.validate(request);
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
            request.setCreatedBy(1L);

            Set<ConstraintViolation<CreateLessonRequest>> violations = validator.validate(request);
            assertTrue(violations.stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("title")));
        }
    }

    @Test
    @DisplayName("Validation: null createdBy triggers a violation on 'createdBy'")
    void validation_nullCreatedBy_violation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            request.setTitle("Valid Title");
            request.setCreatedBy(null);

            Set<ConstraintViolation<CreateLessonRequest>> violations = validator.validate(request);
            assertTrue(violations.stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("createdBy")));
        }
    }
}