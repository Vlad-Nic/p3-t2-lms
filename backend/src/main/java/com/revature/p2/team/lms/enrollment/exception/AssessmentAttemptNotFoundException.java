package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;

public class AssessmentAttemptNotFoundException
        extends NotFoundException {

    public AssessmentAttemptNotFoundException(String message) {
        super(message);
    }
}