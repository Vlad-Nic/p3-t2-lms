package com.revature.p2.team.lms.common.exceptions;

import org.springframework.http.HttpStatus;

/** 404: the requested resource does not exist (or is soft deleted). */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
