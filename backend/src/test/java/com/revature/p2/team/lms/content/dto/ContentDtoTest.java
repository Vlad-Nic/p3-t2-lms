package com.revature.p2.team.lms.content.dto;

import static org.junit.jupiter.api.Assertions.*;

import com.revature.p2.team.lms.content.domain.ProgressStatus;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Instant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

// Test the existing public progress contracts and real Bean Validation constraints.
class ContentDtoTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) factory.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 50, 100})
    void acceptsProgressIncludingBothBoundaries(int percent) {
        ProgressRequest request = new ProgressRequest(percent);
        assertEquals(percent, request.getProgressPercent());
        assertTrue(validator.validate(request).isEmpty());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {-1, 101})
    void rejectsMissingOrOutOfRangeProgress(Integer percent) {
        var violations = validator.validate(new ProgressRequest(percent));
        assertEquals(1, violations.size());
        assertEquals("progressPercent", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    void aDeserializedStyleRequestCanBePopulatedAndValidated() {
        ProgressRequest request = new ProgressRequest();
        assertNull(request.getProgressPercent());
        assertFalse(validator.validate(request).isEmpty());
        request.setProgressPercent(75);
        assertEquals(75, request.getProgressPercent());
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void completionResponsePreservesIdentifiersStateAndTimestamps() {
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        Instant finish = start.plusSeconds(60);
        ProgressResponse response = new ProgressResponse(
                1L, 7L, 30L, ProgressStatus.COMPLETED, 100, start, finish
        );
        assertAll(
                () -> assertEquals(1L, response.getId()),
                () -> assertEquals(7L, response.getLearnerId()),
                () -> assertEquals(30L, response.getLessonId()),
                () -> assertEquals(ProgressStatus.COMPLETED, response.getStatus()),
                () -> assertEquals(100, response.getProgressPercent()),
                () -> assertEquals(start, response.getStartedAt()),
                () -> assertEquals(finish, response.getCompletedAt())
        );
    }

    @Test
    void notStartedResponseDoesNotInventTimestamps() {
        ProgressResponse response = new ProgressResponse(
                1L, 7L, 30L, ProgressStatus.NOT_STARTED, 0, null, null
        );
        assertEquals(ProgressStatus.NOT_STARTED, response.getStatus());
        assertEquals(0, response.getProgressPercent());
        assertNull(response.getStartedAt());
        assertNull(response.getCompletedAt());
    }
}


