package com.revature.p2.team.lms.common.exceptions;

import org.springframework.http.HttpStatus;

/** 409: the request clashes with existing data, e.g. a duplicate email or enrolment. */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
