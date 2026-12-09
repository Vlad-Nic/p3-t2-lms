package com.revature.p2.team.lms.enrollment.exception;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;

public class QuestionOptionNotFoundException extends NotFoundException {

    public QuestionOptionNotFoundException(String message) {
        super(message);
    }
}