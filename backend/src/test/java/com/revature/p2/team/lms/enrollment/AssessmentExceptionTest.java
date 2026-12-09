package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.exception.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentExceptionTest {

    @Test
    void assessmentNotFound_shouldReturn404() {

        var exception =
                new AssessmentNotFoundException("Assessment not found.");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
        assertEquals("Assessment not found.", exception.getMessage());
    }

    @Test
    void questionNotFound_shouldReturn404() {

        var exception =
                new QuestionNotFoundException("Question not found.");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
    }

    @Test
    void questionOptionNotFound_shouldReturn404() {

        var exception =
                new QuestionOptionNotFoundException("Option not found.");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
    }

    @Test
    void invalidAssessmentState_shouldReturn409() {

        var exception =
                new InvalidAssessmentStateException("Invalid state.");

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        assertEquals(
                "INVALID_ASSESSMENT_STATE",
                exception.getCode());
    }

    @Test
    void invalidAssessmentConfiguration_shouldReturn422() {

        var exception =
                new InvalidAssessmentConfigurationException(
                        "Assessment has no questions.");

        assertEquals(
                HttpStatus.UNPROCESSABLE_CONTENT,
                exception.getStatus());

        assertEquals(
                "INVALID_ASSESSMENT_CONFIGURATION",
                exception.getCode());
    }

    @Test
    void invalidAssessmentInput_shouldReturn400() {

        var exception =
                new InvalidAssessmentInputException(
                        "Assessment title is required.");

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());

        assertEquals(
                "INVALID_ASSESSMENT_INPUT",
                exception.getCode());
    }
}