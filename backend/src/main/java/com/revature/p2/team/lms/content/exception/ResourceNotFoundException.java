package com.revature.p2.team.lms.content.exception;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;

public class ResourceNotFoundException extends NotFoundException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}