package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;

public class QuestionNotFoundException extends NotFoundException {

    public QuestionNotFoundException(String message) {
        super(message);
    }
}