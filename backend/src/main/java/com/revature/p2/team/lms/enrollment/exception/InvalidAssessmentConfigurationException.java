package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidAssessmentConfigurationException
        extends ApiException {

    public InvalidAssessmentConfigurationException(String message) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "INVALID_ASSESSMENT_CONFIGURATION",
                message
        );
    }
}