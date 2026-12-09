package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.ConflictException;

public class InvalidAssessmentStateException extends ConflictException {

    public InvalidAssessmentStateException(String message) {
        super("INVALID_ASSESSMENT_STATE", message);
    }
}