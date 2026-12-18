package com.syskan.lms.enrollment.common;

import com.syskan.lms.enrollment.application.AssessmentProblem;

import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    @Test
    void stateInputAndConcurrencyErrorsAreMapped() {

        var handler = new GlobalExceptionHandler();
        var req = new MockHttpServletRequest("POST", "/api/v1/assessments/test");

        assertThat(handler.assessment(new AssessmentProblem(AssessmentProblem.Code.INVALID_STATE, "state"), req)
                .getStatusCode().value()).isEqualTo(409);
        assertThat(handler.assessment(new AssessmentProblem(AssessmentProblem.Code.INVALID_INPUT, "input"), req)
                .getStatusCode().value()).isEqualTo(400);
                
        var conflict = handler.concurrentUpdate(new ObjectOptimisticLockingFailureException("Assessment", "id"), req);
        assertThat(conflict.getStatusCode().value()).isEqualTo(409);
        assertThat(conflict.getBody().code()).isEqualTo("CONCURRENT_UPDATE");
    }
}
