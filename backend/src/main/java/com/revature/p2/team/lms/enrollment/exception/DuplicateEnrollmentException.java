package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.ConflictException;

public class DuplicateEnrollmentException extends ConflictException {

    public DuplicateEnrollmentException(String message) {
        super("ALREADY_ENROLLED", message);
    }
}