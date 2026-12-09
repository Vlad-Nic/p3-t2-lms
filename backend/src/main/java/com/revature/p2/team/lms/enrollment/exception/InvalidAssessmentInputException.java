package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidAssessmentInputException extends ApiException {

    public InvalidAssessmentInputException(String message) {

        super(
                HttpStatus.BAD_REQUEST,
                "INVALID_ASSESSMENT_INPUT",
                message
        );
    }
}