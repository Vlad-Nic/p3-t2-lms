package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;

public class AssessmentNotFoundException extends NotFoundException {

    public AssessmentNotFoundException(String message) {
        super(message);
    }
}